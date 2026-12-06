# Risk Model Evaluation

`evaluate_scores.py` reports precision, recall, F1, false-positive and false-negative rates, ROC-AUC, PR-AUC, and a confusion matrix from a CSV. It requires independently verified labels and numeric model scores; it does not create or infer attack labels.

CSV format:

```csv
actual,score
expected,0
anomalous,100
```

Run with Python 3:

```bash
python tests/ml-evaluation/evaluate_scores.py path/to/verified-labels.csv --threshold 75
```

No trustworthy labeled attack dataset is included in this repository. Do not use fabricated labels or present synthetic functional tests as model accuracy. The application currently uses an uncalibrated 0/100 anomaly indicator, so metrics depend heavily on label quality and the chosen evaluation population; ROC-AUC and PR-AUC do not turn that score into a probability.
