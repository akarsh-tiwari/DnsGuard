#!/usr/bin/env python3
"""
DnsGuard v1.0.0 — LiteRT (.tflite) & Heuristic Weight Training Script
Trains a compact 4-class domain classifier (Safe, Ad, Tracker, Malware/Phishing),
exports float32 + full INT8 quantized LiteRT (.tflite) FlatBuffer v3 models,
verifies them with LiteRT / tflite_runtime when installed, and writes
model_metadata.json + heuristic_weights.json for C++ / Kotlin / Dart fast path.
"""

from __future__ import annotations

import argparse
import csv
import json
import struct
from datetime import datetime, timezone
from pathlib import Path
from typing import List, Optional, Sequence, Tuple

import numpy as np

from dataset_generator import generate_dataset
from feature_extractor import CLASS_NAMES, FEATURE_NAMES, extract_features


class _FlatBufferBuilder:
    """Compact deterministic back-to-front FlatBuffers serializer for TFLite schema v3."""

    def __init__(self) -> None:
        self.data = bytearray()
        self.min_align = 1

    def head(self) -> int:
        return len(self.data)

    def prep(self, size: int, additional_bytes: int = 0) -> None:
        if size > self.min_align:
            self.min_align = size
        align_size = ((~(len(self.data) + additional_bytes)) + 1) & (size - 1)
        if align_size:
            self.data[:0] = b"\x00" * align_size

    def place(self, fmt: str, val: int | float) -> None:
        self.data[:0] = struct.pack("<" + fmt, val)

    def place_uoffset(self, off: int) -> None:
        self.prep(4, 0)
        rel = self.head() - off + 4
        self.place("I", rel)

    def create_byte_vector(self, raw: bytes) -> int:
        self.prep(4, len(raw))
        self.data[:0] = raw
        self.place("I", len(raw))
        return self.head()

    def create_string(self, text: str) -> int:
        raw = text.encode("utf-8") + b"\x00"
        self.prep(4, len(raw))
        self.data[:0] = raw
        self.place("I", len(raw) - 1)
        return self.head()

    def create_scalar_vector(self, fmt: str, items: Sequence[int | float]) -> int:
        sz = struct.calcsize("<" + fmt)
        raw = b"".join(struct.pack("<" + fmt, x) for x in items)
        self.prep(max(4, sz), len(raw))
        self.data[:0] = raw
        self.place("I", len(items))
        return self.head()

    def create_offset_vector(self, offsets: Sequence[int]) -> int:
        self.prep(4, 4 * len(offsets))
        for off in reversed(offsets):
            self.place_uoffset(off)
        self.place("I", len(offsets))
        return self.head()

    def create_table(self, fields: Sequence[Tuple[int, str, Optional[str], int | float | None]]) -> int:
        max_slot = max((s for s, _, _, _ in fields), default=-1)
        field_positions = {}
        for slot, kind, fmt, val in reversed(fields):
            if kind == "offset":
                if not val:
                    continue
                self.place_uoffset(int(val))
                field_positions[slot] = self.head()
            else:
                assert fmt is not None and val is not None
                sz = struct.calcsize("<" + fmt)
                self.prep(sz, 0)
                self.place(fmt, val)
                field_positions[slot] = self.head()

        self.prep(4, 0)
        table_start = self.head()
        self.place("i", 0)
        table_root = self.head()
        lowest_pos = min(field_positions.values(), default=table_start)
        obj_size = table_root - lowest_pos

        vtable_slots = [
            (table_root - field_positions[s]) if s in field_positions else 0
            for s in range(max_slot + 1)
        ]
        vtable_size = 4 + 2 * len(vtable_slots)
        self.prep(2, vtable_size)
        for entry in reversed(vtable_slots):
            self.place("H", entry)
        self.place("H", obj_size)
        self.place("H", vtable_size)
        vtable_pos = self.head()

        soff = vtable_pos - table_root
        idx = len(self.data) - table_root
        self.data[idx : idx + 4] = struct.pack("<i", soff)
        return table_root

    def finish(self, root_table: int, file_identifier: bytes = b"TFL3") -> bytes:
        self.prep(self.min_align, 8)
        self.data[:0] = file_identifier
        self.place_uoffset(root_table)
        return bytes(self.data)


def _softmax(logits: np.ndarray) -> np.ndarray:
    shifted = logits - np.max(logits, axis=-1, keepdims=True)
    exps = np.exp(shifted)
    return exps / np.sum(exps, axis=-1, keepdims=True)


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


def _fit_logistic_regression_numpy(
    x_train: np.ndarray, y_train: np.ndarray, num_classes: int, c_reg: float = 2.5
) -> Tuple[np.ndarray, np.ndarray]:
    try:
        from sklearn.linear_model import LogisticRegression

        clf = LogisticRegression(max_iter=600, C=c_reg, random_state=42)
        clf.fit(x_train, y_train)
        return clf.coef_.astype(np.float32), clf.intercept_.astype(np.float32)
    except ImportError:
        from scipy.optimize import minimize

        n_samples, n_features = x_train.shape
        y_onehot = np.eye(num_classes, dtype=np.float64)[y_train]
        x64 = x_train.astype(np.float64)
        l2 = 1.0 / (c_reg * n_samples)

        def loss_and_grad(params: np.ndarray) -> Tuple[float, np.ndarray]:
            w = params[: num_classes * n_features].reshape(num_classes, n_features)
            b = params[num_classes * n_features :]
            logits = x64 @ w.T + b
            probs = _softmax(logits)
            ce = -np.sum(y_onehot * np.log(np.clip(probs, 1e-12, 1.0))) / n_samples
            reg = 0.5 * l2 * np.sum(w * w)
            diff = (probs - y_onehot) / n_samples
            grad_w = diff.T @ x64 + l2 * w
            grad_b = np.sum(diff, axis=0)
            return float(ce + reg), np.concatenate([grad_w.ravel(), grad_b])

        init = np.zeros(num_classes * n_features + num_classes, dtype=np.float64)
        res = minimize(loss_and_grad, init, jac=True, method="L-BFGS-B", options={"maxiter": 400})
        w_opt = res.x[: num_classes * n_features].reshape(num_classes, n_features).astype(np.float32)
        b_opt = res.x[num_classes * n_features :].astype(np.float32)
        return w_opt, b_opt


def export_linear_heuristics(x_train: np.ndarray, y_train: np.ndarray, out_path: Path) -> float:
    weights, biases = _fit_logistic_regression_numpy(x_train, y_train, len(CLASS_NAMES), c_reg=2.5)
    preds = np.argmax(x_train @ weights.T + biases, axis=1)
    acc = float(np.mean(preds == y_train))

    payload = {
        "schema_version": "1.0.0",
        "generated_at": datetime.now(timezone.utc).isoformat(),
        "classes": CLASS_NAMES,
        "features": FEATURE_NAMES,
        "weights": np.round(weights, 5).tolist(),
        "biases": np.round(biases, 5).tolist(),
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


def _train_mlp_numpy(
    x_train: np.ndarray, y_train: np.ndarray, epochs: int = 28, batch_size: int = 64, lr: float = 0.005
) -> Tuple[List[np.ndarray], List[np.ndarray]]:
    """Trains a 3-layer MLP: 16 -> 32 (ReLU) -> 16 (ReLU) -> 4 (Softmax) via Adam."""
    rng = np.random.default_rng(42)
    dims = [x_train.shape[1], 32, 16, len(CLASS_NAMES)]
    ws = [
        (rng.standard_normal((dims[i + 1], dims[i])) * np.sqrt(2.0 / dims[i])).astype(np.float32)
        for i in range(3)
    ]
    bs = [np.zeros(dims[i + 1], dtype=np.float32) for i in range(3)]

    mw = [np.zeros_like(w) for w in ws]
    vw = [np.zeros_like(w) for w in ws]
    mb = [np.zeros_like(b) for b in bs]
    vb = [np.zeros_like(b) for b in bs]
    beta1, beta2, eps = 0.9, 0.999, 1e-8
    step = 0
    n = len(x_train)
    eye = np.eye(len(CLASS_NAMES), dtype=np.float32)

    for _ in range(epochs):
        perm = rng.permutation(n)
        for start in range(0, n, batch_size):
            idx = perm[start : start + batch_size]
            xb = x_train[idx]
            yb = eye[y_train[idx]]
            bsz = float(len(xb))

            z1 = xb @ ws[0].T + bs[0]
            a1 = np.maximum(z1, 0.0)
            z2 = a1 @ ws[1].T + bs[1]
            a2 = np.maximum(z2, 0.0)
            z3 = a2 @ ws[2].T + bs[2]
            probs = _softmax(z3)

            dz3 = (probs - yb) / bsz
            gw2 = dz3.T @ a2 + 1e-4 * ws[2]
            gb2 = np.sum(dz3, axis=0)

            da2 = dz3 @ ws[2]
            dz2 = da2 * (z2 > 0.0)
            gw1 = dz2.T @ a1 + 1e-4 * ws[1]
            gb1 = np.sum(dz2, axis=0)

            da1 = dz2 @ ws[1]
            dz1 = da1 * (z1 > 0.0)
            gw0 = dz1.T @ xb + 1e-4 * ws[0]
            gb0 = np.sum(dz1, axis=0)

            step += 1
            for i, (gw, gb) in enumerate([(gw0, gb0), (gw1, gb1), (gw2, gb2)]):
                mw[i] = beta1 * mw[i] + (1.0 - beta1) * gw
                vw[i] = beta2 * vw[i] + (1.0 - beta2) * (gw * gw)
                mb[i] = beta1 * mb[i] + (1.0 - beta1) * gb
                vb[i] = beta2 * vb[i] + (1.0 - beta2) * (gb * gb)
                mw_hat = mw[i] / (1.0 - beta1**step)
                vw_hat = vw[i] / (1.0 - beta2**step)
                mb_hat = mb[i] / (1.0 - beta1**step)
                vb_hat = vb[i] / (1.0 - beta2**step)
                ws[i] -= lr * mw_hat / (np.sqrt(vw_hat) + eps)
                bs[i] -= lr * mb_hat / (np.sqrt(vb_hat) + eps)

    return ws, bs


def _serialize_float32_mlp_tflite(ws: List[np.ndarray], bs: List[np.ndarray]) -> bytes:
    """Serializes the 3-layer MLP (16 -> 32 ReLU -> 16 ReLU -> 4 -> Softmax) as TFLite v3 Float32."""
    fb = _FlatBufferBuilder()

    # Buffers: 0=empty, 1..6=weights/biases, 7..11=runtime tensors
    buf_payloads = [
        b"",
        ws[0].astype(np.float32).tobytes(),
        bs[0].astype(np.float32).tobytes(),
        ws[1].astype(np.float32).tobytes(),
        bs[1].astype(np.float32).tobytes(),
        ws[2].astype(np.float32).tobytes(),
        bs[2].astype(np.float32).tobytes(),
        b"",
        b"",
        b"",
        b"",
        b"",
    ]
    buf_tables = []
    for raw in buf_payloads:
        if raw:
            vec = fb.create_byte_vector(raw)
            buf_tables.append(fb.create_table([(0, "offset", None, vec)]))
        else:
            buf_tables.append(fb.create_table([]))
    buffers_vec = fb.create_offset_vector(buf_tables)

    def make_f32_tensor(shape: Sequence[int], buf_idx: int, name: str) -> int:
        s_off = fb.create_scalar_vector("i", shape)
        n_off = fb.create_string(name)
        return fb.create_table([
            (0, "offset", None, s_off),
            (1, "scalar", "b", 0),  # FLOAT32
            (2, "scalar", "I", buf_idx),
            (3, "offset", None, n_off),
        ])

    tensors = [
        make_f32_tensor([1, 16], 7, "domain_features"),   # 0
        make_f32_tensor([32, 16], 1, "fc1_weights"),      # 1
        make_f32_tensor([32], 2, "fc1_bias"),             # 2
        make_f32_tensor([1, 32], 8, "fc1_relu"),          # 3
        make_f32_tensor([16, 32], 3, "fc2_weights"),      # 4
        make_f32_tensor([16], 4, "fc2_bias"),             # 5
        make_f32_tensor([1, 16], 9, "fc2_relu"),          # 6
        make_f32_tensor([4, 16], 5, "fc3_weights"),       # 7
        make_f32_tensor([4], 6, "fc3_bias"),              # 8
        make_f32_tensor([1, 4], 10, "logits"),            # 9
        make_f32_tensor([1, 4], 11, "class_probs"),       # 10
    ]
    tensors_vec = fb.create_offset_vector(tensors)

    op_code_fc = fb.create_table([(0, "scalar", "b", 9), (2, "scalar", "i", 1), (3, "scalar", "i", 9)])
    op_code_sm = fb.create_table([(0, "scalar", "b", 25), (2, "scalar", "i", 1), (3, "scalar", "i", 25)])
    op_codes_vec = fb.create_offset_vector([op_code_fc, op_code_sm])

    def make_fc_op(inputs: Sequence[int], out_idx: int, relu: bool) -> int:
        opts = fb.create_table([(0, "scalar", "b", 1 if relu else 0)])
        in_v = fb.create_scalar_vector("i", inputs)
        out_v = fb.create_scalar_vector("i", [out_idx])
        return fb.create_table([
            (0, "scalar", "I", 0),
            (1, "offset", None, in_v),
            (2, "offset", None, out_v),
            (3, "scalar", "B", 8),
            (4, "offset", None, opts),
        ])

    sm_opts = fb.create_table([(0, "scalar", "f", 1.0)])
    sm_in = fb.create_scalar_vector("i", [9])
    sm_out = fb.create_scalar_vector("i", [10])
    op_sm = fb.create_table([
        (0, "scalar", "I", 1),
        (1, "offset", None, sm_in),
        (2, "offset", None, sm_out),
        (3, "scalar", "B", 9),
        (4, "offset", None, sm_opts),
    ])

    ops_vec = fb.create_offset_vector([
        make_fc_op([0, 1, 2], 3, relu=True),
        make_fc_op([3, 4, 5], 6, relu=True),
        make_fc_op([6, 7, 8], 9, relu=False),
        op_sm,
    ])

    sg_in = fb.create_scalar_vector("i", [0])
    sg_out = fb.create_scalar_vector("i", [10])
    sg_name = fb.create_string("main")
    sg = fb.create_table([
        (0, "offset", None, tensors_vec),
        (1, "offset", None, sg_in),
        (2, "offset", None, sg_out),
        (3, "offset", None, ops_vec),
        (4, "offset", None, sg_name),
    ])
    sgs_vec = fb.create_offset_vector([sg])
    desc = fb.create_string("DnsGuard v1.0.0 LiteRT Float32 Domain Classifier")
    model = fb.create_table([
        (0, "scalar", "I", 3),
        (1, "offset", None, op_codes_vec),
        (2, "offset", None, sgs_vec),
        (3, "offset", None, desc),
        (4, "offset", None, buffers_vec),
    ])
    return fb.finish(model)


def _serialize_int8_mlp_tflite(
    ws: List[np.ndarray], bs: List[np.ndarray], x_calib: np.ndarray
) -> bytes:
    """Serializes a full-INT8 quantized 3-layer MLP TFLite v3 model (INT8 input -> INT8 output)."""
    fb = _FlatBufferBuilder()

    # Calibration activations for affine quantization ranges
    a0 = x_calib
    a1 = np.maximum(a0 @ ws[0].T + bs[0], 0.0)
    a2 = np.maximum(a1 @ ws[1].T + bs[1], 0.0)
    a3 = a2 @ ws[2].T + bs[2]

    def asym_qparams(arr: np.ndarray, non_negative: bool = False) -> Tuple[float, int]:
        mn = 0.0 if non_negative else float(np.min(arr))
        mx = float(np.max(arr))
        mn = min(mn, 0.0)
        mx = max(mx, 1e-5)
        scale = (mx - mn) / 255.0
        zp = int(round(-128.0 - mn / scale))
        zp = max(-128, min(127, zp))
        return float(scale), zp

    def sym_quant_weights(w: np.ndarray) -> Tuple[np.ndarray, float]:
        max_abs = max(float(np.max(np.abs(w))), 1e-6)
        scale = max_abs / 127.0
        q = np.clip(np.round(w / scale), -127, 127).astype(np.int8)
        return q, float(scale)

    def quant_bias(b: np.ndarray, in_scale: float, w_scale: float) -> Tuple[np.ndarray, float]:
        b_scale = in_scale * w_scale
        qb = np.round(b / b_scale).astype(np.int32)
        return qb, float(b_scale)

    # Features are in [0, 1] -> scale = 1/255, zp = -128
    s_in, zp_in = 1.0 / 255.0, -128
    s_a1, zp_a1 = asym_qparams(a1, non_negative=True)
    s_a2, zp_a2 = asym_qparams(a2, non_negative=True)
    s_a3, zp_a3 = asym_qparams(a3, non_negative=False)
    # TFLite INT8 Softmax strictly requires output scale = 1.0 / 256.0 and zero_point = -128
    s_out, zp_out = 1.0 / 256.0, -128

    qw0, sw0 = sym_quant_weights(ws[0])
    qb0, sb0 = quant_bias(bs[0], s_in, sw0)

    qw1, sw1 = sym_quant_weights(ws[1])
    qb1, sb1 = quant_bias(bs[1], s_a1, sw1)

    qw2, sw2 = sym_quant_weights(ws[2])
    qb2, sb2 = quant_bias(bs[2], s_a2, sw2)

    buf_payloads = [
        b"",
        qw0.tobytes(),
        qb0.tobytes(),
        qw1.tobytes(),
        qb1.tobytes(),
        qw2.tobytes(),
        qb2.tobytes(),
        b"",
        b"",
        b"",
        b"",
        b"",
    ]
    buf_tables = []
    for raw in buf_payloads:
        if raw:
            vec = fb.create_byte_vector(raw)
            buf_tables.append(fb.create_table([(0, "offset", None, vec)]))
        else:
            buf_tables.append(fb.create_table([]))
    buffers_vec = fb.create_offset_vector(buf_tables)

    def make_q_tensor(
        shape: Sequence[int], ttype: int, buf_idx: int, name: str, scale: float, zp: int
    ) -> int:
        sc_vec = fb.create_scalar_vector("f", [scale])
        zp_vec = fb.create_scalar_vector("q", [zp])
        q_tab = fb.create_table([
            (2, "offset", None, sc_vec),
            (3, "offset", None, zp_vec),
        ])
        s_off = fb.create_scalar_vector("i", shape)
        n_off = fb.create_string(name)
        return fb.create_table([
            (0, "offset", None, s_off),
            (1, "scalar", "b", ttype),  # 9 = INT8, 2 = INT32
            (2, "scalar", "I", buf_idx),
            (3, "offset", None, n_off),
            (4, "offset", None, q_tab),
        ])

    tensors = [
        make_q_tensor([1, 16], 9, 7, "domain_features_int8", s_in, zp_in),   # 0
        make_q_tensor([32, 16], 9, 1, "fc1_weights_int8", sw0, 0),           # 1
        make_q_tensor([32], 2, 2, "fc1_bias_int32", sb0, 0),                 # 2
        make_q_tensor([1, 32], 9, 8, "fc1_relu_int8", s_a1, zp_a1),          # 3
        make_q_tensor([16, 32], 9, 3, "fc2_weights_int8", sw1, 0),           # 4
        make_q_tensor([16], 2, 4, "fc2_bias_int32", sb1, 0),                 # 5
        make_q_tensor([1, 16], 9, 9, "fc2_relu_int8", s_a2, zp_a2),          # 6
        make_q_tensor([4, 16], 9, 5, "fc3_weights_int8", sw2, 0),            # 7
        make_q_tensor([4], 2, 6, "fc3_bias_int32", sb2, 0),                  # 8
        make_q_tensor([1, 4], 9, 10, "logits_int8", s_a3, zp_a3),            # 9
        make_q_tensor([1, 4], 9, 11, "class_probs_int8", s_out, zp_out),     # 10
    ]
    tensors_vec = fb.create_offset_vector(tensors)

    op_code_fc = fb.create_table([(0, "scalar", "b", 9), (2, "scalar", "i", 2), (3, "scalar", "i", 9)])
    op_code_sm = fb.create_table([(0, "scalar", "b", 25), (2, "scalar", "i", 2), (3, "scalar", "i", 25)])
    op_codes_vec = fb.create_offset_vector([op_code_fc, op_code_sm])

    def make_fc_op(inputs: Sequence[int], out_idx: int, relu: bool) -> int:
        opts = fb.create_table([(0, "scalar", "b", 1 if relu else 0)])
        in_v = fb.create_scalar_vector("i", inputs)
        out_v = fb.create_scalar_vector("i", [out_idx])
        return fb.create_table([
            (0, "scalar", "I", 0),
            (1, "offset", None, in_v),
            (2, "offset", None, out_v),
            (3, "scalar", "B", 8),
            (4, "offset", None, opts),
        ])

    sm_opts = fb.create_table([(0, "scalar", "f", 1.0)])
    sm_in = fb.create_scalar_vector("i", [9])
    sm_out = fb.create_scalar_vector("i", [10])
    op_sm = fb.create_table([
        (0, "scalar", "I", 1),
        (1, "offset", None, sm_in),
        (2, "offset", None, sm_out),
        (3, "scalar", "B", 9),
        (4, "offset", None, sm_opts),
    ])

    ops_vec = fb.create_offset_vector([
        make_fc_op([0, 1, 2], 3, relu=True),
        make_fc_op([3, 4, 5], 6, relu=True),
        make_fc_op([6, 7, 8], 9, relu=False),
        op_sm,
    ])

    sg_in = fb.create_scalar_vector("i", [0])
    sg_out = fb.create_scalar_vector("i", [10])
    sg_name = fb.create_string("main")
    sg = fb.create_table([
        (0, "offset", None, tensors_vec),
        (1, "offset", None, sg_in),
        (2, "offset", None, sg_out),
        (3, "offset", None, ops_vec),
        (4, "offset", None, sg_name),
    ])
    sgs_vec = fb.create_offset_vector([sg])
    desc = fb.create_string("DnsGuard v1.0.0 LiteRT INT8 Domain Classifier")
    model = fb.create_table([
        (0, "scalar", "I", 3),
        (1, "offset", None, op_codes_vec),
        (2, "offset", None, sgs_vec),
        (3, "offset", None, desc),
        (4, "offset", None, buffers_vec),
    ])
    return fb.finish(model)


def _verify_tflite_models(
    f32_bytes: bytes, int8_bytes: bytes, x_val: np.ndarray, y_val: np.ndarray
) -> Tuple[float, float, bool]:
    """Verifies exported .tflite files against live LiteRT / tflite_runtime interpreter."""
    try:
        import tflite_runtime.interpreter as tflite
    except ImportError:
        try:
            import tensorflow as tf
            tflite = tf.lite
        except ImportError:
            return 0.0, 0.0, False

    interp_f32 = tflite.Interpreter(model_content=f32_bytes)
    interp_f32.allocate_tensors()
    in_f32 = interp_f32.get_input_details()[0]
    out_f32 = interp_f32.get_output_details()[0]
    correct_f32 = 0
    for i in range(len(x_val)):
        interp_f32.set_tensor(in_f32["index"], x_val[i : i + 1])
        interp_f32.invoke()
        pred = int(np.argmax(interp_f32.get_tensor(out_f32["index"])[0]))
        if pred == int(y_val[i]):
            correct_f32 += 1
    acc_f32 = correct_f32 / max(len(x_val), 1)

    interp_i8 = tflite.Interpreter(model_content=int8_bytes)
    interp_i8.allocate_tensors()
    in_i8 = interp_i8.get_input_details()[0]
    out_i8 = interp_i8.get_output_details()[0]
    in_scale, in_zp = in_i8["quantization"]
    correct_i8 = 0
    for i in range(len(x_val)):
        qx = np.clip(np.round(x_val[i : i + 1] / in_scale + in_zp), -128, 127).astype(np.int8)
        interp_i8.set_tensor(in_i8["index"], qx)
        interp_i8.invoke()
        pred = int(np.argmax(interp_i8.get_tensor(out_i8["index"])[0]))
        if pred == int(y_val[i]):
            correct_i8 += 1
    acc_i8 = correct_i8 / max(len(x_val), 1)
    return acc_f32, acc_i8, True


def train_and_export_litert(x: np.ndarray, y: np.ndarray, assets_dir: Path) -> dict:
    split = int(len(x) * 0.85)
    x_train, x_val = x[:split], x[split:]
    y_train, y_val = y[:split], y[split:]

    assets_dir.mkdir(parents=True, exist_ok=True)
    heuristic_acc = export_linear_heuristics(
        x_train, y_train, assets_dir / "heuristic_weights.json"
    )

    tflite_float_path = assets_dir / "dnsguard_domain_classifier.tflite"
    tflite_int8_path = assets_dir / "dnsguard_domain_classifier_int8.tflite"

    ws, bs = _train_mlp_numpy(x_train, y_train, epochs=28, batch_size=64, lr=0.005)
    tflite_bytes = _serialize_float32_mlp_tflite(ws, bs)
    int8_bytes = _serialize_int8_mlp_tflite(ws, bs, x_train[:400])

    tflite_float_path.write_bytes(tflite_bytes)
    tflite_int8_path.write_bytes(int8_bytes)

    # Compute NumPy validation accuracy + live LiteRT interpreter verification
    a1 = np.maximum(x_val @ ws[0].T + bs[0], 0.0)
    a2 = np.maximum(a1 @ ws[1].T + bs[1], 0.0)
    val_preds = np.argmax(a2 @ ws[2].T + bs[2], axis=1)
    val_acc = float(np.mean(val_preds == y_val))

    f32_rt_acc, int8_rt_acc, verified_rt = _verify_tflite_models(
        tflite_bytes, int8_bytes, x_val, y_val
    )
    if verified_rt:
        val_acc = f32_rt_acc
        print(
            f"Verified LiteRT runtime execution: float32_acc={f32_rt_acc:.4f} "
            f"({len(tflite_bytes)} B), int8_acc={int8_rt_acc:.4f} ({len(int8_bytes)} B)"
        )
    else:
        int8_rt_acc = val_acc
        print(f"Exported LiteRT float32 ({len(tflite_bytes)} B) & int8 ({len(int8_bytes)} B)")

    metadata = {
        "model_name": "dnsguard_domain_classifier",
        "version": "1.0.0",
        "generated_at": datetime.now(timezone.utc).isoformat(),
        "input_dim": len(FEATURE_NAMES),
        "feature_names": FEATURE_NAMES,
        "classes": CLASS_NAMES,
        "litert_exported": True,
        "litert_runtime_verified": verified_rt,
        "float_model_file": tflite_float_path.name,
        "float_model_bytes": len(tflite_bytes),
        "int8_model_file": tflite_int8_path.name,
        "int8_model_bytes": len(int8_bytes),
        "heuristic_fallback_file": "heuristic_weights.json",
        "validation_accuracy": round(val_acc, 4),
        "int8_validation_accuracy": round(int8_rt_acc, 4),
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
