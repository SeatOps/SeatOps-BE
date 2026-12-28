import importlib.util
import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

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

    def test_diff_limits_only_report_reviewed_paths(self):
        files = [
            {"filename": "sample/cart.py", "status": "modified", "patch": "@@ -1 +1 @@\n-a\n+b"},
            {"filename": "image.png", "status": "added"},
        ]
        diff, paths, omitted = review.build_diff(files)
        self.assertIn("sample/cart.py", diff)
        self.assertEqual(paths, ["sample/cart.py"])
        self.assertEqual(omitted, ["image.png"])

    def test_pr_uses_head_sha_and_lists_changed_files(self):
        event = {"pull_request": {"number": 7, "draft": False, "head": {"sha": "a" * 40}}}
        with patch.object(review, "api", return_value=[{"filename": "sample/cart.py", "patch": "+bug"}]) as get:
            change = review.collect_changes("pull_request", event, "owner/repo", "token")
        self.assertEqual((change["kind"], change["number"], change["sha"]), ("pr", 7, "a" * 40))
        self.assertIn("pulls/7/files", get.call_args.args[1])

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
        with patch.object(review, "api", return_value=[{"number": 1}]) as get:
            self.assertIsNone(review.collect_changes("push", event, "owner/repo", "token"))
        self.assertIn("owner%3Afeature%2Fcart", get.call_args.args[1])


if __name__ == "__main__":
    unittest.main()
