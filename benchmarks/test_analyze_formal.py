import csv
import json
from pathlib import Path
import tempfile
import unittest

from analyze_formal import BUILDS, TASKS, analyze, holm_four


def fixture(folder):
    schedule, rows = [], []
    for offset, task in enumerate(TASKS):
        for trial in range(1, 6):
            pair = f"run-{task}-{trial}"
            for position, build in enumerate(BUILDS, start=1):
                item = dict(task=task, trial=trial, pair_id=pair, collection_run_id="run",
                            variant={"name": build}, phase="formal", attempt_id=f"{pair}-{position}",
                            test_order=len(schedule)+1, pair_order=position)
                schedule.append(item)
                elapsed = 100 + ([-6,-5,-3,-2,-1][trial-1]+offset if position == 1 else 0)
                rows.append(dict(item, variant=build, status="ok", elapsed_ms=elapsed, triggered=True))
    (folder/"schedule.json").write_text(json.dumps(schedule))
    return rows


def ledger(folder, rows):
    with (folder/"trials.csv").open("w", newline="") as file:
        writer = csv.DictWriter(file, rows[0].keys())
        writer.writeheader()
        writer.writerows(rows)


class AnalysisTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.folder = Path(tmp.name)
        self.rows = fixture(self.folder)

    def test_nominal(self):
        ledger(self.folder, list(reversed(self.rows)))
        task = analyze(self.folder,{})["tasks"]["sos"]
        self.assertEqual(task["df"],4)
        self.assertAlmostEqual(task["paired_difference_summary"]["mean_ms"], -3.4)
        self.assertEqual(task["decision"], "fail to reject H0")
        self.assertAlmostEqual(task["holm_adjusted_p"],4*task["raw_p"])
        self.assertLess(task["taskwise_95pct_ci_ms"][1],0)

    def test_missing_and_failed(self):
        self.rows[0].update(status="timeout",elapsed_ms="")
        del self.rows[2]
        ledger(self.folder,self.rows)
        task = analyze(self.folder,{})["tasks"]["sos"]
        self.assertEqual(task["decision"],"untested")
        self.assertIsNone(task["raw_p"])
        self.assertEqual(task["by_build"][BUILDS[0]]["status_counts"], {"timeout":1,"missing_ledger_row":1,"ok":3})
        self.assertEqual(task["by_build"][BUILDS[1]]["valid_successes_without_valid_partner"],2)
        self.assertEqual(task["by_build"][BUILDS[1]]["official_paired_latency"]["n"],3)

    def test_family_size_with_omissions(self):
        self.assertEqual(holm_four({"sos":.01,"alerts":.02}),{"sos":.04,"alerts":.06})
        self.assertEqual(holm_four({"sos":.125,"alerts":.125}),{"sos":.5,"alerts":.5})

    def test_equal_differences_and_protocol_issues(self):
        for i, row in enumerate(self.rows[:10]):
            row["elapsed_ms"] = (100 if i % 2 else 99) + i//2
        ledger(self.folder,self.rows)
        tasks = analyze(self.folder,{"alerts":"documented carryover"})["tasks"]
        self.assertIsNone(tasks["sos"]["raw_p"])
        self.assertIsNone(tasks["alerts"]["raw_p"])
        self.assertEqual(tasks["alerts"]["reasons"],["documented carryover"])

    def test_diagnostic_and_duplicate_exclusion(self):
        self.rows[0]["phase"] = "diagnostic"
        ledger(self.folder,self.rows)
        with self.assertRaisesRegex(ValueError,"Identity mismatch"):
            analyze(self.folder,{})
        self.rows[0]["phase"] = "formal"
        ledger(self.folder,self.rows+[self.rows[0]])
        with self.assertRaisesRegex(ValueError,"duplicate"):
            analyze(self.folder,{})


if __name__ == "__main__":
    unittest.main()
