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

    def test_diff_limits_only_report_reviewed_paths(self):
        files = [
            {"filename": "sample/cart.py", "status": "modified", "patch": "@@ -1 +1 @@\n-a\n+b"},
            {"filename": "image.png", "status": "added"},
        ]
        diff, paths, omitted = review.build_diff(files)
        self.assertIn("sample/cart.py", diff)
        self.assertEqual(paths, ["sample/cart.py"])
        self.assertEqual(omitted, ["image.png"])

    def test_production_code_is_reviewed_first_when_diff_is_too_large(self):
        block = "+" * (review.MAX_DIFF_CHARS // 2)
        names = ["docs/a.md", "k6/seed.sql", "src/test/ATest.java", "src/main/A.java"]
        _, paths, omitted = review.build_diff([{"filename": name, "patch": block} for name in names])
        self.assertEqual(paths, ["src/main/A.java"])
        self.assertEqual(omitted, ["src/test/ATest.java", "docs/a.md", "k6/seed.sql"])

    def test_omitted_files_are_named_up_to_limit(self):
        omitted = [f"f{i}.md" for i in range(review.MAX_OMITTED_NAMES + 3)]
        text = review.format_review({"summary": "", "findings": []}, [], omitted, 2, "a" * 40)
        self.assertIn(f"검토 제외 파일: {len(omitted) + 2}개", text)
        self.assertIn("- `f0.md`", text)
        self.assertNotIn(f"`f{review.MAX_OMITTED_NAMES}.md`", text)
        self.assertIn("- 외 5개", text)

    def test_pr_uses_head_sha_and_lists_changed_files(self):
        event = {"pull_request": {"number": 7, "draft": False, "head": {"sha": "a" * 40}}}
        files = [{"filename": "sample/cart.py", "patch": "+bug"}]
        current = {"head": {"sha": "a" * 40}, "changed_files": 1}
        with patch.object(review, "api", side_effect=[files, current]) as get:
            change = review.collect_changes("pull_request", event, "owner/repo", "token")
        self.assertEqual((change["kind"], change["number"], change["sha"]), ("pr", 7, "a" * 40))
        self.assertEqual(change["unlisted"], 0)
        self.assertIn("pulls/7/files", get.call_args_list[0].args[1])

    def test_pr_is_skipped_when_head_moved_while_listing_files(self):
        event = {"pull_request": {"number": 7, "head": {"sha": "a" * 40}}}
        current = {"head": {"sha": "b" * 40}, "changed_files": 1}
        with patch.object(review, "api", side_effect=[[{"filename": "a.py"}], current]):
            self.assertIsNone(review.collect_changes("pull_request", event, "owner/repo", "token"))

    def test_files_beyond_listing_limit_are_counted(self):
        event = {"pull_request": {"number": 7, "head": {"sha": "a" * 40}}}
        current = {"head": {"sha": "a" * 40}, "changed_files": 620}
        pages = [[{"filename": "a.py"}] * 100 for _ in range(5)]
        with patch.object(review, "api", side_effect=[*pages, current]):
            change = review.collect_changes("pull_request", event, "owner/repo", "token")
        self.assertEqual(change["unlisted"], 120)

    def test_missing_secret_makes_no_network_call(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "event.json"
            path.write_text(json.dumps({"ref": "refs/heads/main", "before": "a" * 40, "after": "b" * 40}), encoding="utf-8")
            env = {
                "GITHUB_EVENT_NAME": "push", "GITHUB_EVENT_PATH": str(path),
                "GITHUB_REPOSITORY": "owner/repo", "GITHUB_TOKEN": "token", "GEMINI_API_KEY": "",
                "GITHUB_STEP_SUMMARY": str(Path(directory) / "summary.md"),
            }
            with patch.dict(os.environ, env), patch.object(review, "api") as get:
                review.main()
            get.assert_not_called()
            self.assertIn("미실행", Path(env["GITHUB_STEP_SUMMARY"]).read_text(encoding="utf-8"))

    def test_push_with_open_pr_is_reviewed_by_pr_event(self):
        event = {"ref": "refs/heads/feature/cart", "before": "a" * 40, "after": "b" * 40}
        with patch.object(review, "api", return_value=[{"number": 1, "base": {"ref": "develop"}}]) as get:
            self.assertIsNone(review.collect_changes("push", event, "owner/repo", "token"))
        self.assertIn("owner%3Afeature%2Fcart", get.call_args.args[1])

    def test_push_is_reviewed_when_open_pr_targets_other_branch(self):
        event = {"ref": "refs/heads/feature/cart", "before": "a" * 40, "after": "b" * 40}
        prs = [{"number": 1, "base": {"ref": "feature/integration"}}]
        with patch.object(review, "api", side_effect=[prs, {"files": [{"filename": "a.py"}]}]):
            change = review.collect_changes("push", event, "owner/repo", "token")
        self.assertEqual(change["files"], [{"filename": "a.py"}])

    def test_first_push_is_compared_with_develop(self):
        event = {"ref": "refs/heads/feature/cart", "before": "0" * 40, "after": "b" * 40}
        with patch.object(review, "api", side_effect=[[], {"files": []}]) as get:
            self.assertIsNotNone(review.collect_changes("push", event, "owner/repo", "token"))
        self.assertIn(f"compare/develop...{'b' * 40}", get.call_args.args[1])

    def test_deleted_branch_is_skipped(self):
        event = {"ref": "refs/heads/feature/cart", "before": "a" * 40, "after": "0" * 40, "deleted": True}
        with patch.object(review, "api") as get:
            self.assertIsNone(review.collect_changes("push", event, "owner/repo", "token"))
        get.assert_not_called()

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

    def test_summary_explains_when_every_file_is_omitted(self):
        change = {"kind": "push", "number": None, "sha": "a" * 40, "unlisted": 0,
                  "files": [{"filename": "big.py", "patch": "+" * (review.MAX_DIFF_CHARS + 1)}]}
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "event.json"
            path.write_text("{}", encoding="utf-8")
            summary = Path(directory) / "summary.md"
            env = {
                "GITHUB_EVENT_NAME": "push", "GITHUB_EVENT_PATH": str(path), "GITHUB_REPOSITORY": "owner/repo",
                "GITHUB_TOKEN": "token", "GEMINI_API_KEY": "test-key", "GITHUB_STEP_SUMMARY": str(summary),
            }
            with patch.dict(os.environ, env), patch.object(review, "collect_changes", return_value=change), \
                    patch.object(review, "review_with_gemini") as gemini:
                review.main()
            gemini.assert_not_called()
            self.assertIn("파일 1개가 모두 제외", summary.read_text(encoding="utf-8"))
            self.assertIn("`big.py`", summary.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
