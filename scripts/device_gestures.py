"""Exercise the debug fixture with real Android input gestures."""

import argparse
import io
import re
import subprocess
import sys
import time
import uuid
import xml.etree.ElementTree as ET

PACKAGE = "io.github.chhsiching.glmquotanotify.debug"
COMPONENT = PACKAGE + "/io.github.chhsiching.glmquotanotify.SeamActivity"
# Expected labels from normal.json's fixed 2026-11-26 clock and five-hour reset.
NORMAL_PREVIOUS_WEEK = "11 月 13 日至11 月 19 日"
NORMAL_CURRENT_WINDOW = "今天 12:42 至 17:42"


class AppNodes(list):
    """App nodes and their app-owned parents from one UIAutomator dump."""

    def __init__(self, root):
        super().__init__(node for node in root.iter("node") if node.get("package") == PACKAGE)
        app_nodes = set(self)
        self.parents = {child: parent for parent in self for child in parent if child in app_nodes}


def parse_app_nodes(xml):
    return AppNodes(ET.fromstring(xml))


def focused_window(window_dump):
    lines = [line for line in window_dump.splitlines()
             if "mCurrentFocus=" in line and not re.search(r"\bmCurrentFocus=null\s*$", line)]
    if len(lines) != 1:
        return None
    match = re.search(r"\bmCurrentFocus=Window\{([0-9a-fA-F]+)\s+u(\d+)\s+([^{}]*)\}", lines[0])
    return match.groups() if match else None


def is_safe_foreground(activity_dump, window_dump, window_details=""):
    focus = focused_window(window_dump)
    if focus is None:
        return False
    window_id, user, title = focus
    resumed = re.compile(r"\b(?:mResumedActivity|topResumedActivity)\s*[:=]\s*ActivityRecord\{"
                         r"[^{}\s]+\s+u" + re.escape(user) + r"\s+" + re.escape(COMPONENT) + r"(?=[\s}])")
    if not any(resumed.search(line) for line in activity_dump.splitlines()):
        return False
    if title == COMPONENT:
        return True

    header = re.compile(r"^[ \t]*Window #\d+ Window\{([0-9a-fA-F]+)\s+u(\d+)\s+([^{}]*)\}:[ \t]*\r?$", re.MULTILINE)
    headers = list(header.finditer(window_details))
    matching = [index for index, item in enumerate(headers)
                if (item.group(1), item.group(2)) == (window_id, user)]
    if len(matching) != 1:
        return False
    index = matching[0]
    if headers[index].group(3) != title:
        return False
    end = headers[index + 1].start() if index + 1 < len(headers) else len(window_details)
    block = window_details[headers[index].end():end]
    owners = re.findall(r"^[ \t]*mOwnerUid=\d+\b[^\r\n]*", block, re.MULTILINE)
    packages = re.findall(r"(?<![\w.])package=([^\s}]+)", owners[0]) if len(owners) == 1 else []
    records = re.findall(r"^[ \t]*mActivityRecord=ActivityRecord\{[^\r\n]*\}", block, re.MULTILINE)
    record = re.compile(r"^[ \t]*mActivityRecord=ActivityRecord\{[^{}\s]+\s+u"
                        + re.escape(user) + r"\s+" + re.escape(COMPONENT) + r"(?=[\s}])")
    return packages == [PACKAGE] and len(records) == 1 and bool(record.search(records[0]))


def node_bounds(node):
    match = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    if not match:
        raise AssertionError("Target has invalid bounds")
    left, top, right, bottom = map(int, match.groups())
    if right <= left or bottom <= top:
        raise AssertionError("Target has empty bounds")
    return left, top, right, bottom


def node_center(node):
    if node.get("enabled") == "false":
        raise AssertionError("Target is disabled")
    left, top, right, bottom = node_bounds(node)
    return (left + right) // 2, (top + bottom) // 2


def target_center(nodes, label):
    matches = [node for node in nodes if label in (node.get("text"), node.get("content-desc"))]
    if len(matches) != 1:
        raise AssertionError(f"Expected one enabled target: {label}")
    return node_center(matches[0])


def find_switch(nodes, label):
    """Find the unique clickable checkable ancestor of a label in the app tree."""
    candidates = set()
    for node in nodes:
        if label not in (node.get("text"), node.get("content-desc")):
            continue
        while node is not None:
            if node.get("checkable") == "true" and node.get("clickable") == "true":
                candidates.add(node)
                break
            node = nodes.parents.get(node)
    if len(candidates) > 1:
        raise AssertionError(f"Ambiguous switch: {label}")
    if not candidates:
        return None
    switch = next(iter(candidates))
    node_center(switch)
    return switch


class Driver:
    def __init__(self, adb, serial):
        self.adb = [adb, "-s", serial]

    def run(self, *args):
        try:
            result = subprocess.run(self.adb + list(args), stdout=subprocess.PIPE,
                                    stderr=subprocess.PIPE, check=True, timeout=20)
        except (OSError, subprocess.SubprocessError) as error:
            raise AssertionError("ADB command failed or timed out") from error
        return result.stdout

    def guard(self):
        activity = self.run("shell", "dumpsys", "activity", "activities").decode("utf-8", "replace")
        window = self.run("shell", "dumpsys", "window").decode("utf-8", "replace")
        if is_safe_foreground(activity, window):
            return
        focus = focused_window(window)
        if focus is not None:
            details = self.run("shell", "dumpsys", "window", "windows").decode("utf-8", "replace")
            current = self.run("shell", "dumpsys", "window").decode("utf-8", "replace")
            if focused_window(current) == focus and is_safe_foreground(activity, current, details):
                return
        raise AssertionError("Debug SeamActivity is not the resumed, focused window")

    def start(self, scenario):
        if scenario not in ("normal", "forecast-normal"):
            raise AssertionError("Unexpected fixture")
        self.run("shell", "am", "start", "-S", "-n", COMPONENT, "--es", "scenario", scenario)
        deadline = time.monotonic() + 15
        while True:
            try:
                self.guard()
                return
            except AssertionError:
                if time.monotonic() >= deadline:
                    raise
                time.sleep(.3)

    def nodes(self):
        self.guard()
        remote = "/data/local/tmp/gqn-gestures-" + uuid.uuid4().hex + ".xml"
        try:
            self.run("shell", "uiautomator", "dump", remote)
            xml = self.run("exec-out", "cat", remote)
        finally:
            # Remove only this invocation's newly created temporary dump.
            self.run("shell", "rm", "-f", remote)
        self.guard()
        try:
            nodes = parse_app_nodes(xml)
        except ET.ParseError as error:
            raise AssertionError("Could not parse the app's UI hierarchy") from error
        if not nodes:
            raise AssertionError("No debug app nodes are visible")
        return nodes

    @staticmethod
    def matching(nodes, label, prefix=False):
        def matches(value):
            return value.startswith(label) if prefix else value == label
        return [node for node in nodes
                if any(matches(node.get(attr, "")) for attr in ("text", "content-desc"))]

    def expect(self, label, *, timeout=10, prefix=False, unique=True):
        deadline = time.monotonic() + timeout
        while True:
            nodes = self.nodes()
            found = self.matching(nodes, label, prefix)
            if len(found) == 1 or (found and not unique):
                return found[0]
            if len(found) > 1:
                raise AssertionError(f"Ambiguous visible target: {label}")
            if time.monotonic() >= deadline:
                raise AssertionError(f"Expected app label: {label}")
            time.sleep(.25)

    def absent(self, label):
        if self.matching(self.nodes(), label):
            raise AssertionError(f"Unexpected app label: {label}")

    def swipe_page(self, direction):
        nodes = self.nodes()
        bounds = []
        for node in nodes:
            try:
                bounds.append(node_bounds(node))
            except AssertionError:
                continue
        if not bounds:
            raise AssertionError("Could not determine app viewport")
        left, top, right, bottom = max(bounds, key=lambda b: (b[2] - b[0]) * (b[3] - b[1]))
        x = (left + right) // 2
        high = top + int((bottom - top) * .28)
        low = top + int((bottom - top) * .75)
        start, end = (low, high) if direction == "down" else (high, low)
        self.guard()
        self.run("shell", "input", "swipe", str(x), str(start), str(x), str(end), "350")
        time.sleep(.35)

    def find_scrolled(self, label, *, prefix=False):
        for attempt in range(7):
            nodes = self.nodes()
            found = self.matching(nodes, label, prefix)
            if len(found) == 1:
                node_bounds(found[0])
                return found[0]
            if len(found) > 1:
                raise AssertionError(f"Ambiguous visible target: {label}")
            if attempt < 6:
                self.swipe_page("down")
        raise AssertionError(f"Could not find app label by scrolling: {label}")

    def tap(self, label, *, scroll=False):
        node = self.find_scrolled(label) if scroll else self.expect(label)
        x, y = target_center([node], label)
        self.tap_at(x, y)

    def tap_at(self, x, y):
        self.guard()
        self.run("shell", "input", "tap", str(x), str(y))
        time.sleep(.35)

    def find_switch_scrolled(self, label):
        for attempt in range(7):
            node = find_switch(self.nodes(), label)
            if node is not None:
                return node
            if attempt < 6:
                self.swipe_page("down")
        raise AssertionError(f"Could not find app switch by scrolling: {label}")

    def tap_switch(self, label):
        node = self.find_switch_scrolled(label)
        self.tap_at(*node_center(node))

    def back(self):
        self.guard()
        self.run("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(.35)

    def top(self):
        for _ in range(4):
            self.swipe_page("up")

    def checked(self, label, value):
        node = self.find_switch_scrolled(label)
        if node.get("checked") != str(value).lower():
            raise AssertionError(f"Unexpected switch state: {label}")

    def screenshot_crop(self, bounds):
        from PIL import Image
        self.guard()
        png = self.run("exec-out", "screencap", "-p")
        self.guard()
        with Image.open(io.BytesIO(png)) as image:
            if bounds[2] > image.width or bounds[3] > image.height:
                raise AssertionError("Chart extends beyond the captured display")
            return image.crop(bounds).convert("RGB")

    def drag_curve(self):
        from PIL import ImageChops
        for _ in range(3):
            node = self.find_scrolled("5 小时剩余额度曲线", prefix=True)
            left, top, right, bottom = bounds = node_bounds(node)
            if bottom - top >= (right - left) * .25:
                break
            self.swipe_page("down")
        else:
            raise AssertionError("Too little of the curve is visible to drag")
        before = self.screenshot_crop(bounds)
        x0 = left + int((right - left) * .80)
        x1 = left + int((right - left) * .94)
        y = (top + bottom) // 2
        self.guard()
        try:
            gesture = subprocess.Popen(self.adb + ["shell", "input", "swipe", str(x0), str(y),
                                                   str(x1), str(y), "5000"],
                                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        except OSError as error:
            raise AssertionError("Could not start chart gesture") from error
        try:
            time.sleep(.7)
            during = self.screenshot_crop(bounds)
            if gesture.poll() is not None:
                raise AssertionError("Chart gesture ended before the capture")
        finally:
            try:
                code = gesture.wait(timeout=8)
            except subprocess.TimeoutExpired as error:
                gesture.kill()
                gesture.wait()
                raise AssertionError("Chart gesture timed out") from error
        if code:
            raise AssertionError("Chart gesture failed")
        after = self.screenshot_crop(bounds)

        def changed(a, b):
            difference = ImageChops.difference(a, b).convert("L")
            return sum(difference.histogram()[21:])

        transient = changed(before, during)
        background = changed(before, after)
        minimum = max(1500, int((right - left) * (bottom - top) * .003))
        if transient < minimum or transient <= background * 2 + 500:
            raise AssertionError("No measurable transient curve feedback during the swipe")
        print(f"  Curve feedback: {transient} changed pixels during the held swipe")


def settings(driver):
    driver.start("normal")
    driver.tap("设置")
    driver.tap("余量提醒 30% 和 15%", scroll=True)
    driver.tap("余量提醒 20% 和 10%")
    driver.expect("余量提醒 20% 和 10%")
    driver.tap("重置额度")
    driver.checked("自动重置", False)
    driver.tap_switch("自动重置")
    driver.checked("自动重置", True)
    driver.tap_switch("自动重置")
    driver.checked("自动重置", False)
    driver.back()
    driver.expect("设置")


def account(driver):
    driver.start("normal")
    driver.tap("设置")
    driver.tap("账号")
    driver.tap("小明")
    driver.tap("移除账号", scroll=True)
    driver.expect("移除 小明？")
    driver.tap("取消")
    driver.absent("移除 小明？")
    driver.tap("移除账号")
    driver.expect("移除 小明？")
    driver.back()
    driver.absent("移除 小明？")
    driver.tap("移除账号")
    driver.expect("移除 小明？")
    driver.tap("移除")
    driver.expect("暂无账号")


def statistics(driver):
    driver.start("normal")
    driver.tap("用量统计")
    driver.expect("统计")
    driver.tap("近 7 天", scroll=True)
    driver.tap("Token", scroll=True)
    nodes = driver.nodes()
    if not any(node.get("content-desc", "").endswith(" Token") for node in nodes):
        raise AssertionError("Token chart values did not appear")
    driver.tap("类型")
    driver.expect("缓存命中", unique=False)
    driver.tap("前 7 天", scroll=True)
    driver.expect(NORMAL_PREVIOUS_WEEK)
    driver.tap("后 7 天")
    driver.absent(NORMAL_PREVIOUS_WEEK)
    if driver.expect("后 7 天").get("enabled") != "false":
        raise AssertionError("The next period should be disabled at the current period")


def records(driver):
    driver.start("normal")
    driver.tap("用量统计")
    driver.tap("记录")
    driver.expect("窗口记录")
    driver.tap(NORMAL_CURRENT_WINDOW, scroll=True)
    driver.expect("5 小时窗口")
    driver.back()
    driver.expect("窗口记录")
    driver.back()
    driver.expect("用量统计")


def reset(driver):
    driver.start("normal")
    driver.tap("重置 5 小时额度", scroll=True)
    driver.expect("重置 5 小时额度？")
    driver.tap("取消")
    driver.absent("重置 5 小时额度？")
    driver.tap("重置 5 小时额度")
    driver.expect("重置 5 小时额度？")
    driver.back()
    driver.absent("重置 5 小时额度？")
    driver.tap("重置 5 小时额度")
    driver.expect("重置 5 小时额度？")
    driver.tap("重置")
    driver.top()
    driver.expect("正在重置 5 小时额度…")


def curve(driver):
    driver.start("forecast-normal")
    driver.drag_curve()


CASES = {"settings": settings, "account": account, "statistics": statistics,
         "records": records, "reset": reset, "curve": curve}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True, help="Explicit ADB device serial")
    parser.add_argument("--adb", default="adb", help="ADB executable (default: adb on PATH)")
    parser.add_argument("--case", action="append", choices=CASES,
                        help="Run only this case; repeat to select more than one")
    args = parser.parse_args()
    if not re.fullmatch(r"[A-Za-z0-9._:-]+", args.serial):
        parser.error("Invalid ADB serial")
    selected = args.case or list(CASES)
    if "curve" in selected:
        try:
            import PIL  # noqa: F401
        except ImportError:
            parser.error("The curve case needs Pillow: python -m pip install Pillow")
    driver = Driver(args.adb, args.serial)
    try:
        for name in selected:
            print(f"RUN {name}", flush=True)
            CASES[name](driver)
            print(f"PASS {name}", flush=True)
    except AssertionError as error:
        print(f"FAIL {name}: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
