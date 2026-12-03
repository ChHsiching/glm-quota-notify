#!/usr/bin/env python3
"""Find the native expansion control in one notification shade row."""

import re
import sys
import xml.etree.ElementTree as ET

TITLES = {
    "low30": "5 小时额度剩余 28%",
    "low15": "5 小时额度剩余 9%",
    "pace": "5 小时额度 18 分钟后用完",
    "out": "5 小时额度已用完",
    "weeklow": "每周额度剩余 6%",
    "weekout": "每周额度已用完",
    "resetsoon": "5 小时额度 25 分钟后重置",
    "resetgot": "获得 1 次重置额度",
    "resetexp": "重置额度 42 分钟后过期",
    "recovered": "5 小时额度已重置",
    "autoreset": "5 小时额度已自动重置",
    "fgs": "额度监控运行中",
    "peaksoon": "10 分钟后进入高峰时段",
    "peakend": "高峰时段已结束",
    "failed": "无法更新额度",
    "badkey": "Key 已失效",
    "test": "测试提醒",
}
ACTION = "使用重置额度"
ACTION_CASES = {"low15", "pace", "out", "weeklow", "weekout", "resetgot", "resetexp", "fgs", "failed"}


def inspect(path, kind):
    root = ET.parse(path).getroot()
    parents = {child: parent for parent in root.iter() for child in parent}
    title = next((node for node in root.iter("node") if node.get("text") == TITLES[kind]), None)
    if title is None:
        return "WAIT"
    row = title
    while row is not None and row.get("resource-id") != "com.android.systemui:id/expandableNotificationRow":
        row = parents.get(row)
    if row is None:
        return "WAIT"
    control = next((node for node in row.iter("node") if node.get("resource-id") == "android:id/expand_button"), None)
    if control is not None and control.get("content-desc") in {"Expand", "展开"}:
        bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", control.get("bounds", ""))
        if bounds:
            x1, y1, x2, y2 = map(int, bounds.groups())
            return f"TAP {(x1 + x2) // 2} {(y1 + y2) // 2}"
    action = "停止监控" if kind == "fgs" else "重试" if kind == "failed" else "使用" if kind in {"resetgot", "resetexp"} else ACTION
    if kind in ACTION_CASES and not any(node.get("text") == action for node in row.iter("node")):
        return "WAIT"
    return "READY"


if __name__ == "__main__":
    try:
        print(inspect(sys.argv[1], sys.argv[2]))
    except (OSError, ET.ParseError, KeyError, IndexError):
        print("WAIT")
