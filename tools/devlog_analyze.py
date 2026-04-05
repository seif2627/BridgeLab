#!/usr/bin/env python3
import argparse
import csv
import gzip
import json
import math
import os
from collections import Counter

try:
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
except Exception:
    matplotlib = None
    plt = None


def open_jsonl(path):
    if path.endswith(".gz"):
        return gzip.open(path, "rt", encoding="utf-8", errors="replace")
    return open(path, "rt", encoding="utf-8", errors="replace")


def parse_records(path):
    with open_jsonl(path) as handle:
        for line in handle:
            line = line.strip()
            if not line:
                continue
            try:
                yield json.loads(line)
            except Exception:
                continue


def save_placeholder_plot(path, title, message):
    if plt is None:
        save_plot_note(path, title, message)
        return

    plt.figure(figsize=(6.4, 4.0))
    plt.axis("off")
    plt.title(title)
    plt.text(0.5, 0.5, message, ha="center", va="center", wrap=True)
    plt.tight_layout()
    plt.savefig(path, dpi=160)
    plt.close()


def save_plot_note(path, title, message):
    note_path = path + ".txt"
    with open(note_path, "w", encoding="utf-8") as handle:
        handle.write(title)
        handle.write("\n")
        handle.write(message)
        handle.write("\n")


def build_placements_rows(placements):
    rows = []
    for record in placements:
        dx = float(record.get("dx", 0.0) or 0.0)
        dy = float(record.get("dy", 0.0) or 0.0)
        dz = float(record.get("dz", 0.0) or 0.0)
        horiz = math.sqrt(dx * dx + dz * dz)

        looked_at = record.get("lookedAt") or {}
        detection = record.get("detection") or {}

        rows.append({
            "systemTimeMs": record.get("systemTimeMs"),
            "intervalMs": record.get("intervalMs"),
            "dx": dx,
            "dy": dy,
            "dz": dz,
            "horizontalDist": horiz,
            "sideHit": looked_at.get("sideHit", record.get("faceHit", -1)),
            "blockX": looked_at.get("blockX"),
            "blockY": looked_at.get("blockY"),
            "blockZ": looked_at.get("blockZ"),
            "typeOfHit": looked_at.get("typeOfHit"),
            "clickMode": record.get("clickMode", detection.get("clickMode")),
            "classification": record.get("classification", detection.get("classification")),
            "timing": record.get("timing", detection.get("timing")),
            "mode": record.get("mode", detection.get("mode")),
            "cps": record.get("cps", detection.get("cps")),
            "bps": record.get("bps", detection.get("bps")),
            "groundTruthLabel": record.get("groundTruthLabel"),
            "hint": record.get("hint"),
            "blockName": record.get("blockName"),
            "blockId": record.get("blockId"),
            "blockMeta": record.get("blockMeta"),
        })

    return rows, [
        "systemTimeMs",
        "intervalMs",
        "dx",
        "dy",
        "dz",
        "horizontalDist",
        "sideHit",
        "blockX",
        "blockY",
        "blockZ",
        "typeOfHit",
        "clickMode",
        "classification",
        "timing",
        "mode",
        "cps",
        "bps",
        "groundTruthLabel",
        "hint",
        "blockName",
        "blockId",
        "blockMeta",
    ]


def write_csv_rows(path, rows, columns):
    with open(path, "w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=columns)
        writer.writeheader()
        for row in rows:
            writer.writerow(row)


def write_confusion(rows, out_dir):
    path_csv = os.path.join(out_dir, "confusion.csv")
    path_png = os.path.join(out_dir, "confusion.png")

    if not rows:
        write_csv_rows(path_csv, [], ["groundTruthLabel", "classification"])
        save_placeholder_plot(path_png, "Confusion", "No placement data available.")
        return

    labels = sorted({(row.get("groundTruthLabel") or "UNKNOWN") for row in rows})
    classes = sorted({(row.get("classification") or "UNKNOWN") for row in rows})
    confusion = {
        label: {classification: 0 for classification in classes}
        for label in labels
    }
    for row in rows:
        label = row.get("groundTruthLabel") or "UNKNOWN"
        classification = row.get("classification") or "UNKNOWN"
        confusion[label][classification] += 1

    csv_rows = []
    for label in labels:
        csv_row = {"groundTruthLabel": label}
        for classification in classes:
            csv_row[classification] = confusion[label][classification]
        csv_rows.append(csv_row)
    write_csv_rows(path_csv, csv_rows, ["groundTruthLabel"] + classes)

    if not labels or not classes:
        save_placeholder_plot(path_png, "Confusion", "No classification rows available.")
        return

    if plt is None:
        save_plot_note(path_png, "Confusion", "Plot skipped because matplotlib is not installed.")
        return

    matrix = [[confusion[label][classification] for classification in classes] for label in labels]
    plt.figure(figsize=(7.0, 4.8))
    plt.imshow(matrix, aspect="auto")
    plt.xticks(range(len(classes)), classes, rotation=45, ha="right")
    plt.yticks(range(len(labels)), labels)
    plt.title("Confusion: groundTruthLabel vs classification")
    plt.colorbar()
    plt.tight_layout()
    plt.savefig(path_png, dpi=160)
    plt.close()


def write_interval_histogram(rows, out_dir):
    path_png = os.path.join(out_dir, "interval_hist.png")

    if not rows:
        save_placeholder_plot(path_png, "Placement interval histogram (ms)", "No placement data available.")
        return

    series = []
    for row in rows:
        try:
            value = float(row.get("intervalMs"))
        except (TypeError, ValueError):
            continue
        if value > 0:
            series.append(value)
    if not series:
        save_placeholder_plot(path_png, "Placement interval histogram (ms)", "No timed placement intervals available.")
        return

    if plt is None:
        save_plot_note(path_png, "Placement interval histogram (ms)",
                       "Plot skipped because matplotlib is not installed.")
        return

    plt.figure(figsize=(6.8, 4.2))
    plt.hist(series, bins=min(30, max(10, int(math.sqrt(len(series)) * 2))))
    plt.title("Placement interval histogram (ms)")
    plt.xlabel("ms")
    plt.ylabel("count")
    plt.tight_layout()
    plt.savefig(path_png, dpi=160)
    plt.close()


def write_bps_timeline(rows, out_dir):
    path_png = os.path.join(out_dir, "bps_timeline.png")

    if not rows:
        save_placeholder_plot(path_png, "BPS over time (per placement)", "No placement data available.")
        return

    timeline = []
    for row in rows:
        try:
            system_time_ms = int(row.get("systemTimeMs"))
            bps = float(row.get("bps"))
        except (TypeError, ValueError):
            continue
        timeline.append((system_time_ms, bps))

    timeline.sort(key=lambda item: item[0])
    if not timeline:
        save_placeholder_plot(path_png, "BPS over time (per placement)", "No timestamped BPS data available.")
        return

    if plt is None:
        save_plot_note(path_png, "BPS over time (per placement)",
                       "Plot skipped because matplotlib is not installed.")
        return

    base_time = timeline[0][0]
    times = [(system_time_ms - base_time) / 1000.0 for system_time_ms, _ in timeline]
    bps_values = [bps for _, bps in timeline]

    plt.figure(figsize=(7.0, 4.2))
    plt.step(times, bps_values, where="post")
    plt.title("BPS over time (per placement)")
    plt.xlabel("seconds from start")
    plt.ylabel("bps")
    plt.tight_layout()
    plt.savefig(path_png, dpi=160)
    plt.close()


def main():
    parser = argparse.ArgumentParser(description="Analyze Ghost Bridge Coach dev recorder JSONL logs.")
    parser.add_argument("log", help="dev-*.jsonl or dev-*.jsonl.gz")
    parser.add_argument("--out", default="out_devlog", help="output folder")
    args = parser.parse_args()

    os.makedirs(args.out, exist_ok=True)

    type_counts = Counter()
    placements = []
    ticks = []
    labels = Counter()

    for record in parse_records(args.log):
        record_type = record.get("type", "")
        type_counts[record_type] += 1
        label = record.get("groundTruthLabel")
        if label:
            labels[label] += 1

        if record_type == "placement":
            placements.append(record)
        elif record_type == "tick":
            ticks.append(record)

    rows, columns = build_placements_rows(placements)
    write_csv_rows(os.path.join(args.out, "placements.csv"), rows, columns)

    write_confusion(rows, args.out)
    write_interval_histogram(rows, args.out)
    write_bps_timeline(rows, args.out)

    summary = {
        "file": os.path.abspath(args.log),
        "outDir": os.path.abspath(args.out),
        "typeCounts": dict(type_counts),
        "labelCounts": dict(labels),
        "placements": int(type_counts.get("placement", 0)),
        "ticks": int(type_counts.get("tick", 0)),
        "mouseEvents": int(type_counts.get("mouse", 0)),
        "keyboardEvents": int(type_counts.get("keyboard", 0)),
        "sessionEvents": int(type_counts.get("session", 0)),
    }

    with open(os.path.join(args.out, "summary.json"), "w", encoding="utf-8") as handle:
        json.dump(summary, handle, indent=2, sort_keys=True)

    print("Wrote:", os.path.abspath(args.out))
    if plt is None:
        print("Note: matplotlib is not installed; CSV and summary outputs were generated, plot PNGs were skipped.")
    print(json.dumps(summary, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
