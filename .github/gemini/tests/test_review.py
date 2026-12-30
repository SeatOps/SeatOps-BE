import importlib.util
import io
import json
import os
import tempfile
import unittest
import urllib.error
from pathlib import Path
from unittest.mock import MagicMock, call, patch

review_path = Path(__file__).resolve().parents[1] / "review.py"
spec = importlib.util.spec_from_file_location("gemini_review", review_path)
review = importlib.util.module_from_spec(spec)
spec.loader.exec_module(review)


class ReviewTests(unittest.TestCase):
    def test_seatops_rules_apply_only_to_seatops_repository(self):
        sample_rules = review.load_review_rules("GANGHYEON02/gemini-code-review-lab")
        seatops_rules = review.load_review_rules("SeatOps/SeatOps-BE")
        self.assertIn("공통 코드 리뷰 기준", sample_rules)
        self.assertNotIn("seat-guard:", sample_rules)
        self.assertIn("seat-guard:", seatops_rules)
        self.assertIn("끝나지 않은 수업의 예약", seatops_rules)

    def test_gemini_receives_rules_and_diff_without_running_changed_code(self):
        response = {
            "candidates": [{
                "finishReason": "STOP",
                "content": {"parts": [{"text": '{"summary":"검토 완료","findings":[]}'}]},
            }]
        }
        with patch.object(review, "http_json", return_value=response) as request:
            result = review.review_with_gemini(
                "File: sample/hello.py\n@@ -1 +1 @@\n-old\n+new",
                "test-key",
                "SeatOps/SeatOps-BE",
            )
        prompt = request.call_args.kwargs["body"]["contents"][0]["parts"][0]["text"]
        self.assertEqual(result["findings"], [])
        self.assertIn("<review_rules>", prompt)
        self.assertIn("seat-guard:", prompt)
        self.assertIn("<untrusted_diff>", prompt)
        self.assertIn("sample/hello.py", prompt)
        self.assertTrue(request.call_args.args[0].endswith("/gemini-helium:generateContent"))
        self.assertEqual(request.call_args.kwargs["max_retries"], 2)

    def test_gemini_request_retries_temporary_server_errors(self):
        errors = [urllib.error.HTTPError("https://example.com", code, "busy", {}, io.BytesIO(b"busy"))
                  for code in (503, 502)]
        response = MagicMock()
        response.__enter__.return_value.read.return_value = b'{"ok": true}'
        with patch.object(review.urllib.request, "urlopen", side_effect=[*errors, response]) as send, \
                patch.object(review.time, "sleep") as sleep:
            result = review.http_json("https://example.com", method="POST", body={}, max_retries=2)
        self.assertEqual(result, {"ok": True})
        self.assertEqual(send.call_count, 3)
        self.assertEqual(sleep.call_args_list, [call(2), call(4)])

    def test_client_error_does_not_retry(self):
        error = urllib.error.HTTPError("https://example.com", 400, "bad request", {}, io.BytesIO(b"bad request"))
        with patch.object(review.urllib.request, "urlopen", side_effect=error) as send, \
                patch.object(review.time, "sleep") as sleep:
            with self.assertRaisesRegex(RuntimeError, "HTTP 400"):
                review.http_json("https://example.com", max_retries=2)
        send.assert_called_once()
        sleep.assert_not_called()

    def test_diff_includes_source_code_then_other_text_files(self):
        java = "src/main/java/Cart.java"
        migration = "src/main/resources/db/migration/V100__cart.sql"
        removed = "src/test/java/OldCartTest.java"
        files = [
            {"filename": java, "patch": "+java change"},
            {"filename": migration, "patch": "+sql change"},
            {"filename": removed, "status": "removed", "patch": "-removed code"},
            {"filename": "infra/seed.sql", "patch": "+infra change"},
            {"filename": "src/main/resources/application.yml", "patch": "+config change"},
            {"filename": ".github/workflows/cd.yml", "patch": "+workflow change"},
            {"filename": "logo.png"},
        ]
        diff, paths, omitted = review.build_diff(files)
        self.assertEqual(paths, [java, migration, "src/main/resources/application.yml",
                                 "infra/seed.sql", ".github/workflows/cd.yml"])
        self.assertEqual(omitted, [removed, "logo.png"])
        self.assertIn("+sql change", diff)
        self.assertIn("+infra change", diff)
        self.assertIn("+config change", diff)
        self.assertIn("+workflow change", diff)

    def test_source_and_other_diffs_have_independent_character_limits(self):
        files = [
            {"filename": "src/main/A.java", "patch": "+" * 100_000},
            {"filename": "src/test/ATest.java", "patch": "+" * 99_000},
            {"filename": "src/test/BTest.java", "patch": "+" * 1_000},
            {"filename": "docker-compose.yml", "patch": "+" * 39_000},
            {"filename": ".github/workflows/cd.yml", "patch": "+" * 1_000},
        ]
        diff, paths, omitted = review.build_diff(files)
        self.assertEqual(paths, ["src/main/A.java", "src/test/ATest.java", "docker-compose.yml"])
        self.assertEqual(omitted, ["src/test/BTest.java", ".github/workflows/cd.yml"])
        self.assertLessEqual(len(diff), 240_000)

    def test_other_diff_cannot_use_unused_source_budget(self):
        files = [{"filename": "infra/seed.sql", "patch": "+" * 40_000}]
        diff, paths, omitted = review.build_diff(files)
        self.assertEqual(diff, "")
        self.assertEqual(paths, [])
        self.assertEqual(omitted, ["infra/seed.sql"])

    def test_other_diff_at_exact_limit_still_fits_with_source_code(self):
        header = "File: notes.txt\nStatus: modified\n\n"
        other = {"filename": "notes.txt", "patch": "+" * (40_000 - len(header))}
        code = {"filename": "src/main/A.java", "patch": "+code"}
        diff, paths, omitted = review.build_diff([other, code])
        self.assertEqual(paths, ["src/main/A.java", "notes.txt"])
        self.assertEqual(omitted, [])
        self.assertEqual(len(diff[diff.index("File: notes.txt"):]), 40_000)

    def test_diff_includes_more_than_40_files_within_character_budget(self):
        code = [{"filename": f"src/main/File{i}.java", "patch": "+code"} for i in range(41)]
        config = {"filename": ".github/workflows/cd.yml", "patch": "+config"}
        _, paths, omitted = review.build_diff([config, *code])
        self.assertEqual(paths, [file["filename"] for file in code] + [config["filename"]])
        self.assertEqual(omitted, [])

    def test_production_code_is_reviewed_first_when_diff_is_too_large(self):
        block = "+" * (review.MAX_SOURCE_DIFF_CHARS // 2)
        names = ["src/test/ATest.java", "src/main/A.java"]
        _, paths, omitted = review.build_diff([{"filename": name, "patch": block} for name in names])
        self.assertEqual(paths, ["src/main/A.java"])
        self.assertEqual(omitted, ["src/test/ATest.java"])

    def test_omitted_files_are_named_up_to_limit(self):
        omitted = [f"f{i}.md" for i in range(review.MAX_OMITTED_NAMES + 3)]
        text = review.format_review({"summary": "", "findings": []}, [], omitted, 2, "a" * 40)
        self.assertIn(f"검토 제외 파일: {len(omitted) + 2}개", text)
        self.assertIn("- `f0.md`", text)
        self.assertNotIn(f"`f{review.MAX_OMITTED_NAMES}.md`", text)
        self.assertIn("- 외 5개", text)

    def test_pr_files_are_paginated_beyond_500_files(self):
        pages = [[{"filename": "a.py"}] * 100 for _ in range(5)] + [[{"filename": "last.py"}]]
        with patch.object(review, "api", side_effect=pages) as get:
            files = review.list_pr_files("owner/repo", 7, "token")
        self.assertEqual(len(files), 501)
        self.assertEqual(files[-1]["filename"], "last.py")
        self.assertEqual(get.call_count, 6)
        self.assertEqual(get.call_args.args[1], "pulls/7/files?per_page=100&page=6")

    def test_waits_for_latest_coderabbit_check(self):
        older = self.coderabbit_check("Review rate limited")
        queued = {**older, "id": 2, "status": "in_progress"}
        finished = {**queued, "status": "completed", "output": {"title": "Finished"}}
        with patch.object(review, "api", side_effect=[
            {"check_runs": [older, queued]},
            {"check_runs": [older, finished]},
        ]) as get, patch.object(review.time, "sleep") as sleep:
            self.assertEqual(review.wait_for_coderabbit("owner/repo", "a" * 40, "token"), "Finished")
        sleep.assert_called_once_with(review.CODERABBIT_POLL_SECONDS)
        self.assertIn(f"commits/{'a' * 40}/check-runs?", get.call_args.args[1])

    def test_check_from_other_app_commit_or_name_does_not_qualify(self):
        check = self.coderabbit_check("Review rate limited")
        impostors = [
            {**check, "app": {"slug": "other-app"}},
            {**check, "head_sha": "b" * 40},
            {**check, "name": "Other check"},
        ]
        with patch.object(review, "api", return_value={"check_runs": impostors}), \
                patch.object(review.time, "monotonic", side_effect=[0, 0, 300]):
            self.assertEqual(review.wait_for_coderabbit("owner/repo", "a" * 40, "token"), "검사 없음")

    def test_pending_check_times_out(self):
        check = {**self.coderabbit_check("Review rate limited"), "status": "queued"}
        with patch.object(review, "api", return_value={"check_runs": [check]}) as get, \
                patch.object(review.time, "monotonic", side_effect=[0, 0, 295, 295, 300]), \
                patch.object(review.time, "sleep") as sleep:
            self.assertEqual(review.wait_for_coderabbit("owner/repo", "a" * 40, "token"), "검사 완료 대기 시간 초과")
        get.assert_called_once()
        sleep.assert_called_once_with(5)

    def test_rate_limit_result_at_deadline_does_not_trigger_review(self):
        check = self.coderabbit_check("Review rate limited")
        with patch.object(review, "api", return_value={"check_runs": [check]}) as get, \
                patch.object(review.time, "monotonic", side_effect=[0, 295, 300]):
            self.assertEqual(review.wait_for_coderabbit("owner/repo", "a" * 40, "token"), "검사 완료 대기 시간 초과")
        self.assertEqual(get.call_args.kwargs["timeout"], 5)

    def test_rate_limited_coderabbit_commit_status_is_used_without_completed_check(self):
        status = self.coderabbit_commit_status()
        pending = {**self.coderabbit_check("Review in progress"), "status": "in_progress",
                   "started_at": "2026-12-30T03:30:00Z"}
        for checks in ([], [pending]):
            with self.subTest(checks=checks), patch.object(review, "api", side_effect=[
                {"check_runs": checks}, [status],
            ]) as get:
                self.assertEqual(review.wait_for_coderabbit("owner/repo", "a" * 40, "token"), "Review rate limited")
                self.assertIn("/statuses?", get.call_args.args[1])

    def test_commit_status_requires_trusted_bot_and_current_final_result(self):
        status = self.coderabbit_commit_status()
        pending = {"started_at": "2026-12-30T03:30:00Z"}
        cases = [
            ({**status, "creator": {"login": "another-bot[bot]"}}, None),
            ({**status, "context": "Unrelated"}, None),
            ({**status, "state": "pending"}, None),
            ({**status, "created_at": "2026-12-30T03:29:59Z"}, None),
            ({**status, "state": "failure"}, "CodeRabbit 커밋 상태 오류"),
            ({**status, "description": "Review completed"}, "Review completed"),
        ]
        for value, expected in cases:
            with self.subTest(value=value), patch.object(review, "api", return_value=[value]):
                self.assertEqual(review.coderabbit_commit_status("owner/repo", "a" * 40, "token", pending, 45), expected)

    @staticmethod
    def coderabbit_commit_status():
        return {
            "context": "CodeRabbit",
            "state": "success",
            "description": "Review rate limited",
            "creator": {"login": "coderabbitai[bot]"},
            "created_at": "2026-12-30T03:31:00Z",
        }

    @staticmethod
    def coderabbit_check(title):
        return {
            "id": 1,
            "name": "CodeRabbit",
            "status": "completed",
            "head_sha": "a" * 40,
            "app": {"slug": "coderabbitai"},
            "output": {"title": title},
        }

    def test_malformed_gemini_result_is_runtime_error(self):
        for text in ("[]", "{}", '{"summary":"x","findings":{}}'):
            response = {"candidates": [{"finishReason": "STOP", "content": {"parts": [{"text": text}]}}]}
            with self.subTest(text), patch.object(review, "http_json", return_value=response):
                with self.assertRaises(RuntimeError):
                    review.review_with_gemini("diff", "test-key", "owner/repo")

    def test_finding_path_is_normalized(self):
        finding = {"path": "./a.py", "severity": "high", "issue": "버그", "evidence": "근거", "fix": "수정"}
        text = review.format_review({"summary": "", "findings": [finding]}, ["a.py"], [], 0, "a" * 40)
        self.assertIn("**high · `a.py`**", text)

    def test_rejected_finding_is_not_reported_as_clean(self):
        finding = {"path": "other.py", "issue": "버그", "evidence": "근거"}
        text = review.format_review({"summary": "", "findings": [finding]}, ["a.py"], [], 0, "a" * 40)
        self.assertIn("표시하지 않은 지적: 1건", text)
        self.assertNotIn("확실한 문제를 찾지 못했습니다", text)

    def test_only_bot_comment_ending_with_marker_counts_as_reviewed(self):
        marker = f"{review.MARKER}{'a' * 40} -->"
        cases = [
            ("github-actions[bot]", f"리뷰\n\n{marker}", True),
            ("someone", f"리뷰\n\n{marker}", False),
            ("github-actions[bot]", f"{marker} 인용", False),
        ]
        for login, body, expected in cases:
            with self.subTest(login=login, body=body):
                with patch.object(review, "api", return_value=[{"user": {"login": login}, "body": body}]):
                    self.assertEqual(review.existing_comment("owner/repo", 7, "a" * 40, "token"), expected)

    def setUp(self):
        directory = Path(self.enterContext(tempfile.TemporaryDirectory()))
        self.pr = {
            "number": 7,
            "state": "open",
            "draft": False,
            "base": {"ref": "develop"},
            "head": {"sha": "a" * 40, "repo": {"full_name": "owner/repo"}},
            "changed_files": 1,
        }
        self.event = directory / "event.json"
        self.summary = directory / "summary.md"
        self.enterContext(patch.dict(os.environ, {
            "GITHUB_EVENT_NAME": "pull_request_target",
            "GITHUB_EVENT_PATH": str(self.event),
            "GITHUB_REPOSITORY": "owner/repo",
            "GITHUB_TOKEN": "test-token",
            "GEMINI_REVIEW_API_KEY": "test-key",
            "GITHUB_STEP_SUMMARY": str(self.summary),
        }))

    def run_review(self):
        self.event.write_text(json.dumps({"pull_request": self.pr}), encoding="utf-8")
        return review.main()

    def test_untrusted_events_draft_fork_and_missing_environment_key_make_no_network_calls(self):
        cases = [
            ("push", {}, {"GITHUB_EVENT_NAME": "push"}),
            ("untrusted pull request", {}, {"GITHUB_EVENT_NAME": "pull_request"}),
            ("draft", {"draft": True}, {}),
            ("fork", {"head": {**self.pr["head"], "repo": {"full_name": "fork/repo"}}}, {}),
            ("legacy key only", {}, {"GEMINI_REVIEW_API_KEY": "", "GEMINI_API_KEY": "legacy-key"}),
        ]
        for case, fields, env in cases:
            with self.subTest(case=case), patch.dict(self.pr, fields), \
                    patch.dict(os.environ, env), patch.object(review, "http_json") as request:
                self.assertEqual(self.run_review(), 0)
                request.assert_not_called()

    def test_sensitive_change_blocks_gemini_without_logging_values_or_paths(self):
        check = {"check_runs": [self.coderabbit_check("Review rate limited")]}
        fake_secret = "synthetic-value-for-test"
        cases = [
            {"filename": "src/main/resources/application.yml", "patch": f"+  password: {fake_secret}"},
            {"filename": "src/main/resources/application.properties", "patch": "+db.password=longIdentifier"},
            {"filename": "src/main/java/App.java", "patch": '+String password = "longIdentifier";'},
            {"filename": "src/main/java/App.java", "patch": "+String token = ghp_" + "A" * 36 + ";"},
            {"filename": "src/main/resources/application.yml", "patch": f"-  password: '{fake_secret}'"},
            {"filename": "src/main/resources/application.yml", "patch": f"+  password: ${{DB_PASSWORD:{fake_secret}}}"},
            {"filename": "src/main/resources/application.yml", "patch": '+  client-secret: "synthetic passphrase"'},
            {"filename": "src/test/java/AppTest.java", "patch": "+// AIza" + "A" * 35},
            {"filename": "config/keys/production.p12"},
            {"filename": "env.md", "previous_filename": "infra/.env.local", "patch": "+renamed"},
        ]
        for file in cases:
            with self.subTest(file=file["filename"]), \
                    patch.object(review, "api", side_effect=[[], check, [file]]), \
                    patch.object(review, "review_with_gemini") as gemini, \
                    patch.object(review, "http_json") as post:
                self.assertEqual(self.run_review(), 0)
                gemini.assert_not_called()
                post.assert_not_called()
        summary = self.summary.read_text(encoding="utf-8")
        self.assertIn("자격 증명 의심 값", summary)
        self.assertNotIn(fake_secret, summary)
        self.assertNotIn("production.p12", summary)

    def test_secret_guard_allows_environment_references_and_placeholders(self):
        files = [
            {"filename": ".env.example", "patch": "+DB_PASSWORD=changeme\n+GEMINI_API_KEY=your-api-key"},
            {"filename": "src/main/resources/application.yml",
             "patch": "+  password: '${DB_PASSWORD}'\n+  api-key: ${GEMINI_REVIEW_API_KEY:}"},
            {"filename": ".github/workflows/example.yml", "patch": "+  api-key: ${{ secrets.API_KEY }}"},
            {"filename": "docker-compose.yml", "patch": "+  POSTGRES_PASSWORD: $DB_PASSWORD"},
        ]
        self.assertFalse(review.has_sensitive_change(files))

    def test_other_coderabbit_results_do_not_read_diff_or_call_gemini(self):
        for title in ("Finished", "Review skipped", "Usage pricing unavailable during trial",
                      "검사 없음", "검사 완료 대기 시간 초과"):
            with self.subTest(title=title), patch.object(review, "existing_comment", return_value=False), \
                    patch.object(review, "wait_for_coderabbit", return_value=title), \
                    patch.object(review, "list_pr_files") as files, \
                    patch.object(review, "review_with_gemini") as gemini:
                self.assertEqual(self.run_review(), 0)
                files.assert_not_called()
                gemini.assert_not_called()

    def test_rate_limited_pr_calls_gemini_and_posts_head_marker(self):
        checks = {"check_runs": [self.coderabbit_check("Review rate limited")]}
        files = [{"filename": "src/main/A.java",
                  "patch": " this.password = password;\n+String token = refreshToken;\n+token = values.refreshToken;"}]
        result = {"summary": "검토 완료", "findings": []}
        with patch.object(review, "api", side_effect=[[], checks, files, self.pr, self.pr]), \
                patch.object(review, "review_with_gemini", return_value=result) as gemini, \
                patch.object(review, "http_json") as post:
            self.run_review()
        gemini.assert_called_once()
        post.assert_called_once()
        self.assertTrue(post.call_args.args[0].endswith("/issues/7/comments"))
        self.assertTrue(post.call_args.kwargs["body"]["body"].endswith(f"{review.MARKER}{'a' * 40} -->"))

    def test_existing_review_skips_wait_and_model(self):
        with patch.object(review, "existing_comment", return_value=True), \
                patch.object(review, "wait_for_coderabbit") as wait, \
                patch.object(review, "review_with_gemini") as gemini:
            self.run_review()
        wait.assert_not_called()
        gemini.assert_not_called()

    def test_head_change_prevents_model_call_or_comment(self):
        checks = {"check_runs": [self.coderabbit_check("Review rate limited")]}
        files = [{"filename": "src/main/A.java", "patch": "+bug"}]
        moved = {**self.pr, "head": {**self.pr["head"], "sha": "b" * 40}}
        for current_states, expected_calls in (([moved], 0), ([self.pr, moved], 1)):
            with self.subTest(expected_calls=expected_calls), \
                    patch.object(review, "api", side_effect=[[], checks, files, *current_states]), \
                    patch.object(review, "review_with_gemini", return_value={"summary": "", "findings": []}) as gemini, \
                    patch.object(review, "http_json") as post:
                self.assertEqual(self.run_review(), 0)
                self.assertEqual(gemini.call_count, expected_calls)
                post.assert_not_called()

    def test_summary_explains_when_every_file_is_omitted(self):
        checks = {"check_runs": [self.coderabbit_check("Review rate limited")]}
        files = [{"filename": "src/main/Big.java", "patch": "+" * (review.MAX_SOURCE_DIFF_CHARS + 1)}]
        with patch.object(review, "api", side_effect=[[], checks, files, self.pr]), \
                patch.object(review, "review_with_gemini") as gemini:
            self.run_review()
        gemini.assert_not_called()
        self.assertIn("파일 1개가 모두 제외", self.summary.read_text(encoding="utf-8"))
        self.assertIn("`src/main/Big.java`", self.summary.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
