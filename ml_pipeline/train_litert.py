#!/usr/bin/env python3
"""
DnsGuard v1.0.0 — LiteRT (.tflite) & Heuristic Weight Training Script
Trains a compact 4-class domain classifier (Safe, Ad, Tracker, Malware/Phishing),
exports float32 + INT8 quantized LiteRT (.tflite) models, model_metadata.json,
and linear fallback weights (heuristic_weights.json) for C++ / Kotlin / Dart fast path.
"""

from __future__ import annotations

import argparse
import csv
import json
from datetime import datetime, timezone
from pathlib import Path
from typing import List, Tuple

import numpy as np

from dataset_generator import generate_dataset
from feature_extractor import CLASS_NAMES, FEATURE_NAMES, extract_features


def load_or_build_dataset(csv_path: Path | None) -> Tuple[np.ndarray, np.ndarray]:
    xs: List[List[float]] = []
    ys: List[int] = []

    if csv_path and csv_path.exists():
        with csv_path.open("r", encoding="utf-8") as fh:
            reader = csv.DictReader(fh)
            for row in reader:
                xs.append([float(row[name]) for name in FEATURE_NAMES])
                ys.append(int(row["label"]))
    else:
        for domain, label in generate_dataset(samples_per_class=1500, seed=42):
            xs.append(extract_features(domain))
            ys.append(label)

    return np.asarray(xs, dtype=np.float32), np.asarray(ys, dtype=np.int32)


def export_linear_heuristics(x_train: np.ndarray, y_train: np.ndarray, out_path: Path) -> float:
    from sklearn.linear_model import LogisticRegression

    clf = LogisticRegression(max_iter=600, multi_class="multinomial", C=2.5)
    clf.fit(x_train, y_train)
    acc = float(clf.score(x_train, y_train))

    payload = {
        "schema_version": "1.0.0",
        "generated_at": datetime.now(timezone.utc).isoformat(),
        "classes": CLASS_NAMES,
        "features": FEATURE_NAMES,
        "weights": np.round(clf.coef_, 5).tolist(),
        "biases": np.round(clf.intercept_, 5).tolist(),
        "thresholds": {
            "block_malware": 0.52,
            "block_ad": 0.58,
            "block_tracker": 0.62,
        },
        "train_accuracy": round(acc, 4),
    }
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(payload, indent=2), encoding="utf-8")
    print(f"Exported heuristic_weights.json (acc={acc:.4f}) -> {out_path}")
    return acc


def train_and_export_litert(
    x: np.ndarray, y: np.ndarray, assets_dir: Path
) -> dict:
    split = int(len(x) * 0.85)
    x_train, x_val = x[:split], x[split:]
    y_train, y_val = y[:split], y[split:]

    heuristic_acc = export_linear_heuristics(
        x_train, y_train, assets_dir / "heuristic_weights.json"
    )

    tflite_float_path = assets_dir / "dnsguard_domain_classifier.tflite"
    tflite_int8_path = assets_dir / "dnsguard_domain_classifier_int8.tflite"
    val_acc = heuristic_acc
    exported_tflite = False

    try:
        import tensorflow as tf

        model = tf.keras.Sequential([
            tf.keras.layers.Input(shape=(len(FEATURE_NAMES),), name="domain_features"),
            tf.keras.layers.Dense(32, activation="relu"),
            tf.keras.layers.Dropout(0.15),
            tf.keras.layers.Dense(16, activation="relu"),
            tf.keras.layers.Dense(len(CLASS_NAMES), activation="softmax", name="class_probs"),
        ])
        model.compile(
            optimizer=tf.keras.optimizers.Adam(learning_rate=0.004),
            loss="sparse_categorical_crossentropy",
            metrics=["accuracy"],
        )
        model.fit(
            x_train,
            y_train,
            validation_data=(x_val, y_val),
            epochs=22,
            batch_size=64,
            verbose=1,
        )
        _, val_acc_raw = model.evaluate(x_val, y_val, verbose=0)
        val_acc = float(val_acc_raw)

        # Float32 LiteRT export
        converter = tf.lite.TFLiteConverter.from_keras_model(model)
        tflite_bytes = converter.convert()
        tflite_float_path.write_bytes(tflite_bytes)

        # Full INT8 quantized LiteRT export
        def rep_dataset():
            for i in range(min(300, len(x_train))):
                yield [x_train[i : i + 1]]

        q_converter = tf.lite.TFLiteConverter.from_keras_model(model)
        q_converter.optimizations = [tf.lite.Optimize.DEFAULT]
        q_converter.representative_dataset = rep_dataset
        q_converter.target_spec.supported_ops = [tf.lite.OpsSet.TFLITE_BUILTINS_INT8]
        q_converter.inference_input_type = tf.int8
        q_converter.inference_output_type = tf.int8
        int8_bytes = q_converter.convert()
        tflite_int8_path.write_bytes(int8_bytes)
        exported_tflite = True
        print(f"Exported LiteRT float32 ({len(tflite_bytes)} B) & int8 ({len(int8_bytes)} B)")
    except ImportError:
        print("TensorFlow not installed; skipping .tflite binary generation (heuristic_weights.json ready).")

    metadata = {
        "model_name": "dnsguard_domain_classifier",
        "version": "1.0.0",
        "generated_at": datetime.now(timezone.utc).isoformat(),
        "input_dim": len(FEATURE_NAMES),
        "feature_names": FEATURE_NAMES,
        "classes": CLASS_NAMES,
        "litert_exported": exported_tflite,
        "float_model_file": tflite_float_path.name,
        "int8_model_file": tflite_int8_path.name,
        "heuristic_fallback_file": "heuristic_weights.json",
        "validation_accuracy": round(val_acc, 4),
        "heuristic_accuracy": round(heuristic_acc, 4),
        "target_latency_ms": 2.0,
    }
    meta_path = assets_dir / "model_metadata.json"
    meta_path.write_text(json.dumps(metadata, indent=2), encoding="utf-8")
    print(f"Wrote {meta_path}")
    return metadata


def main() -> None:
    parser = argparse.ArgumentParser(description="Train DnsGuard LiteRT classifier")
    parser.add_argument("--csv", type=Path, default=None)
    parser.add_argument("--assets-dir", type=Path, default=Path("assets"))
    args = parser.parse_args()

    x, y = load_or_build_dataset(args.csv)
    train_and_export_litert(x, y, args.assets_dir)


if __name__ == "__main__":
    main()
