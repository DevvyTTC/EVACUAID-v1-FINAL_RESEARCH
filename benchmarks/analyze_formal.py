"""Analyze one completed original EVACUAID collection, including unsuccessful outcomes."""
import argparse
import csv
import json
import math
import statistics
from collections import Counter, defaultdict
from decimal import Decimal, InvalidOperation
from pathlib import Path

import scipy
from scipy import stats

TASKS = ("sos", "alerts", "route_display", "map_readiness")
BUILDS = ("optimized-candidate", "unoptimized-candidate")
PAIRS = 5
ALPHA = 0.05


def check(condition, message):
    if not condition:
        raise ValueError(message)


def timing(value):
    try:
        value = Decimal(str(value))
    except InvalidOperation:
        raise ValueError("Invalid successful timing") from None
    check(value.is_finite() and value >= 0, "Invalid successful timing")
    return value


def summary(values):
    return {"n": len(values), "mean_ms": statistics.fmean(values) if values else None,
            "sample_sd_ms": statistics.stdev(values) if len(values) >= 2 else None}


def holm_four(observed):
    """Give untested members their original family slots."""
    highest = 0
    result = {}
    for i, (task, p) in enumerate(sorted(observed.items(), key=lambda item: item[1])):
        highest = max(highest, (len(TASKS) - i) * p)
        result[task] = min(1.0, highest)
    return result


def read_originals(directory):
    schedule = json.loads((directory / "schedule.json").read_text(encoding="utf-8"))
    check(isinstance(schedule, list) and len(schedule) == 40, "Expected original 40-attempt schedule.")
    ids, pair_ids, pairs = {}, {}, defaultdict(dict)
    run_ids, orders = set(), set()
    positions = defaultdict(set)
    for item in schedule:
        attempt, task, pair = item["attempt_id"], item["task"], item["pair_id"]
        trial, build = int(item["trial"]), item["variant"]["name"]
        order, position = int(item["test_order"]), int(item["pair_order"])
        key = task, trial
        check(item["phase"] == "formal" and task in TASKS and build in BUILDS and 1 <= trial <= PAIRS,
              f"Unexpected planned attempt {attempt}")
        check(attempt and attempt not in ids and build not in pairs[key], f"Duplicate planned attempt {attempt}")
        check(pair and pair_ids.setdefault(key, pair) == pair and item["collection_run_id"], "Conflicting or missing ID")
        check(order not in orders and position in (1, 2) and position not in positions[key], "Invalid scheduled order")
        orders.add(order)
        positions[key].add(position)
        run_ids.add(item["collection_run_id"])
        pairs[key][build] = attempt
        ids[attempt] = item
    check(len(run_ids) == 1 and orders == set(range(1, 41)) and len(set(pair_ids.values())) == 20
          and len(pairs) == 20 and all(set(x) == set(BUILDS) for x in pairs.values()), "Invalid formal design")
    rows = {}
    with (directory / "trials.csv").open(newline="", encoding="utf-8-sig") as handle:
        for row in csv.DictReader(handle):
            attempt = row["attempt_id"]
            check(attempt in ids and attempt not in rows, f"Unexpected or duplicate ledger attempt {attempt}")
            plan = ids[attempt]
            check(all(str(plan[k]) == row[k] for k in ("phase", "task", "trial", "collection_run_id", "pair_id",
                                                        "test_order", "pair_order"))
                  and row["variant"] == plan["variant"]["name"], f"Identity mismatch for {attempt}")
            check(row["status"] and row["triggered"].lower() in ("true", "false"), f"Invalid status for {attempt}")
            if row["status"] == "ok":
                check(row["triggered"].lower() == "true", "Success without a recorded trigger")
                timing(row["elapsed_ms"])
            rows[attempt] = row
    return run_ids.pop(), pairs, rows


def analyze(directory, issues):
    run_id, pairs, rows = read_originals(directory)
    results, probabilities = {}, {}
    for task in TASKS:
        counts = {b: Counter() for b in BUILDS}
        triggered = Counter()
        paired = {b: [] for b in BUILDS}
        complete, diffs = [], []
        for trial in range(1, PAIRS + 1):
            attempts = pairs[task, trial]
            times = {}
            for build in BUILDS:
                row = rows.get(attempts[build])
                status = row["status"] if row else "missing_ledger_row"
                counts[build][status] += 1
                if row:
                    triggered[build] += row["triggered"].lower() == "true"
                if status == "ok":
                    times[build] = timing(row["elapsed_ms"])
            if len(times) == 2:
                for build in BUILDS:
                    paired[build].append(float(times[build]))
                diffs.append(float(times[BUILDS[0]] - times[BUILDS[1]]))
                complete.append(rows[attempts[BUILDS[0]]]["pair_id"])
        by_build = {}
        for build in BUILDS:
            successes = counts[build]["ok"]
            by_build[build] = {"scheduled": PAIRS, "status_counts": dict(counts[build]),
                "recorded_triggers": triggered[build], "successes_per_scheduled_slot": successes / PAIRS,
                "success_rate_among_recorded_triggers": successes / triggered[build] if triggered[build] else None,
                "valid_successes_without_valid_partner": successes - len(complete),
                "official_paired_latency": summary(paired[build])}
        result = results[task] = {"by_build": by_build, "complete_original_pair_ids": complete,
            "paired_differences_ms": diffs, "paired_difference_summary": summary(diffs), "raw_p": None,
            "holm_adjusted_p": None, "taskwise_95pct_ci_ms": None, "t": None, "df": None,
            "decision": "untested", "reasons": []}
        if len(complete) != PAIRS:
            result["reasons"].append(f"{len(complete)}/5 original pairs complete")
        if task in issues:
            result["reasons"].append(issues[task])
        if len(complete) == PAIRS and len(set(diffs)) == 1:
            result["reasons"].append("zero sample variance of paired differences")
        if result["reasons"]:
            continue
        test = stats.ttest_1samp(diffs, popmean=0, alternative="two-sided")
        ci = test.confidence_interval(confidence_level=0.95)
        check(all(math.isfinite(x) for x in [test.statistic, test.pvalue, ci.low, ci.high]), "Nonfinite test result")
        result.update(t=float(test.statistic), df=4, raw_p=float(test.pvalue),
                      taskwise_95pct_ci_ms=[float(ci.low), float(ci.high)])
        probabilities[task] = result["raw_p"]
    for task, adjusted in holm_four(probabilities).items():
        results[task].update(holm_adjusted_p=adjusted, decision="reject H0" if adjusted <= ALPHA else "fail to reject H0")
    return {"collection_run_id": run_id, "scipy_version": scipy.__version__, "family_alpha": ALPHA,
            "planned_hypotheses": list(TASKS), "difference_direction": "optimized minus unoptimized (milliseconds)",
            "estimand": "mean difference among jointly successful original pairs on the study phone",
            "confidence_intervals": "task-wise, unadjusted", "tasks": results}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--protocol-issue", action="append", nargs=2, metavar=("TASK", "REASON"), default=[],
                        help="a documented protocol or assumption violation determined before inspecting p-values")
    args = parser.parse_args()
    issues = dict(args.protocol_issue)
    if len(issues) != len(args.protocol_issue) or not set(issues) <= set(TASKS) or not all(s.strip() for s in issues.values()):
        parser.error("Supply one nonempty reason per affected task.")
    try:
        print(json.dumps(analyze(args.directory, issues), indent=2, allow_nan=False))
    except (ValueError, KeyError, OSError, TypeError) as exc:
        parser.exit(2, f"Cannot analyze collection: {exc}\n")
