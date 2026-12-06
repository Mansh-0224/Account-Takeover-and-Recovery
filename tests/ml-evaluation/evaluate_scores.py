#!/usr/bin/env python3
"""Evaluate saved binary risk scores against independently verified labels."""

import argparse
import csv
import math
import sys


def metrics(rows, threshold):
    tp = fp = tn = fn = 0
    positives = negatives = 0
    for actual, score in rows:
        predicted = score >= threshold
        if actual:
            positives += 1
            tp += predicted
            fn += not predicted
        else:
            negatives += 1
            fp += predicted
            tn += not predicted
    precision = tp / (tp + fp) if tp + fp else 0.0
    recall = tp / positives if positives else 0.0
    f1 = 2 * precision * recall / (precision + recall) if precision + recall else 0.0
    fpr = fp / negatives if negatives else 0.0
    fnr = fn / positives if positives else 0.0
    auc = roc_auc(rows)
    pr_auc = precision_recall_auc(rows)
    return {"tp": tp, "fp": fp, "tn": tn, "fn": fn, "precision": precision, "recall": recall,
            "f1": f1, "false_positive_rate": fpr, "false_negative_rate": fnr,
            "roc_auc": auc, "precision_recall_auc": pr_auc}


def roc_auc(rows):
    positives = [score for actual, score in rows if actual]
    negatives = [score for actual, score in rows if not actual]
    if not positives or not negatives:
        return None
    wins = sum(1.0 if p > n else 0.5 if p == n else 0.0 for p in positives for n in negatives)
    return wins / (len(positives) * len(negatives))


def precision_recall_auc(rows):
    if not any(actual for actual, _ in rows):
        return None
    thresholds = sorted({score for _, score in rows}, reverse=True)
    points = [(0.0, 1.0)]
    for threshold in thresholds:
        result = metrics_without_auc(rows, threshold)
        points.append((result["recall"], result["precision"]))
    points.append((1.0, 0.0))
    points.sort(key=lambda point: point[0])
    area = 0.0
    for (r0, p0), (r1, p1) in zip(points, points[1:]):
        area += (r1 - r0) * (p0 + p1) / 2.0
    return area


def metrics_without_auc(rows, threshold):
    tp = fp = positives = 0
    for actual, score in rows:
        if actual:
            positives += 1
            tp += score >= threshold
        else:
            fp += score >= threshold
    return {"recall": tp / positives if positives else 0.0,
            "precision": tp / (tp + fp) if tp + fp else 1.0}


def load_rows(path):
    rows = []
    with open(path, newline="", encoding="utf-8-sig") as stream:
        reader = csv.DictReader(stream)
        if not reader.fieldnames or not {"actual", "score"}.issubset(reader.fieldnames):
            raise ValueError("CSV must include actual and score columns.")
        for line, row in enumerate(reader, start=2):
            label = row["actual"].strip().lower()
            if label not in {"0", "1", "expected", "anomalous"}:
                raise ValueError(f"Line {line}: actual must be 0/1 or expected/anomalous.")
            score = float(row["score"])
            if not math.isfinite(score):
                raise ValueError(f"Line {line}: score must be finite.")
            rows.append((label in {"1", "anomalous"}, score))
    if not rows:
        raise ValueError("CSV contains no observations.")
    return rows


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("csv_file", help="CSV with independently verified actual labels and numeric anomaly scores")
    parser.add_argument("--threshold", type=float, default=75.0, help="Score cutoff (default: 75)")
    args = parser.parse_args()
    try:
        result = metrics(load_rows(args.csv_file), args.threshold)
    except (OSError, ValueError) as error:
        print(f"Evaluation failed: {error}", file=sys.stderr)
        return 2
    print("Evaluation is only as reliable as the independently verified labels and dataset provenance.")
    print(f"Threshold: {args.threshold:g}")
    print(f"Confusion matrix: TP={result['tp']} FP={result['fp']} TN={result['tn']} FN={result['fn']}")
    for name in ("precision", "recall", "f1", "false_positive_rate", "false_negative_rate", "roc_auc", "precision_recall_auc"):
        value = result[name]
        print(f"{name}: {'unavailable' if value is None else f'{value:.4f}'}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
