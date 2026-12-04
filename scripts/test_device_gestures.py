import contextlib
import io
import unittest

from device_gestures import Driver, find_switch, is_safe_foreground, node_center, parse_app_nodes, target_center

ACTIVITY = ("topResumedActivity=ActivityRecord{abc u0 "
            "io.github.chhsiching.glmquotanotify.debug/"
            "io.github.chhsiching.glmquotanotify.SeamActivity t1}")
POPUP_FOCUS = "mCurrentFocus=Window{32aa29 u0 弹出式窗口}"
POPUP_BLOCK = '''  Window #110 Window{32aa29 u0 弹出式窗口}:
    mDisplayId=0 taskId=3169
    mOwnerUid=10553 showForAllUsers=false package=io.github.chhsiching.glmquotanotify.debug appop=NONE
    mAttrs={...}
    mActivityRecord=ActivityRecord{115009114 u0 io.github.chhsiching.glmquotanotify.debug/io.github.chhsiching.glmquotanotify.SeamActivity t3169}
  Window #109 Window{abcd u0 other.window}:
    mOwnerUid=10123 package=other.package appop=NONE
'''


class VisibleNodesTest(unittest.TestCase):
    def test_returns_only_nodes_belonging_to_the_debug_package(self):
        xml = b'''<hierarchy>
          <node package="other.app" text="private" bounds="[0,0][20,20]" />
          <node package="io.github.chhsiching.glmquotanotify.debug"
                text="Settings" bounds="[10,20][110,80]" />
        </hierarchy>'''
        nodes = parse_app_nodes(xml)
        self.assertEqual([node.get("text") for node in nodes], ["Settings"])

    def test_focus_requires_the_debug_activity_and_its_window(self):
        activity = ("mResumedActivity: ActivityRecord{abc u0 "
                    "io.github.chhsiching.glmquotanotify.debug/"
                    "io.github.chhsiching.glmquotanotify.SeamActivity t1}")
        window = ("mCurrentFocus=Window{def u0 "
                  "io.github.chhsiching.glmquotanotify.debug/"
                  "io.github.chhsiching.glmquotanotify.SeamActivity}")
        self.assertTrue(is_safe_foreground(activity, window))
        self.assertFalse(is_safe_foreground(activity.replace("SeamActivity", "MainActivity"), window))
        self.assertFalse(is_safe_foreground(activity, window.replace("SeamActivity", "MainActivity")))
        self.assertFalse(is_safe_foreground(activity, window.replace("SeamActivity", "SeamActivityExtra")))
        self.assertFalse(is_safe_foreground(activity, "mCurrentFocus=Window{other.package}"))

    def test_popup_focus_requires_its_exact_window_owner_and_activity(self):
        self.assertTrue(is_safe_foreground(ACTIVITY, POPUP_FOCUS, POPUP_BLOCK))
        bad_blocks = [
            POPUP_BLOCK.replace("Window{32aa29 u0", "Window{32aa29f u0"),
            POPUP_BLOCK.replace("package=io.github.chhsiching.glmquotanotify.debug ", "package=other.package "),
            POPUP_BLOCK.replace("package=io.github.chhsiching.glmquotanotify.debug ", "package=io.github.chhsiching.glmquotanotify.debug.evil "),
            POPUP_BLOCK.replace("package=io.github.chhsiching.glmquotanotify.debug ", "package=other.package package=io.github.chhsiching.glmquotanotify.debug "),
            POPUP_BLOCK.replace("glmquotanotify.SeamActivity t3169", "glmquotanotify.MainActivity t3169"),
            POPUP_BLOCK.replace("    mActivityRecord=", "  Window #108 Window{ffff u0 other}:\n    mActivityRecord="),
            POPUP_BLOCK.replace("Window{32aa29 u0 弹出式窗口}", "Window{32aa29 u0 other.window}"),
            POPUP_BLOCK + POPUP_BLOCK,
        ]
        for block in bad_blocks:
            with self.subTest(block=bad_blocks.index(block)):
                self.assertFalse(is_safe_foreground(ACTIVITY, POPUP_FOCUS, block))
        self.assertFalse(is_safe_foreground(ACTIVITY.replace("SeamActivity", "MainActivity"), POPUP_FOCUS, POPUP_BLOCK))
        self.assertFalse(is_safe_foreground(ACTIVITY, POPUP_FOCUS.replace("32aa29", "32aa290"), POPUP_BLOCK))
        self.assertFalse(is_safe_foreground(ACTIVITY, POPUP_FOCUS + "\n" + POPUP_FOCUS, POPUP_BLOCK))

    def test_null_focus_entries_do_not_mask_one_active_window(self):
        self.assertTrue(is_safe_foreground(ACTIVITY, "mCurrentFocus=null\n" + POPUP_FOCUS, POPUP_BLOCK))
        self.assertFalse(is_safe_foreground(ACTIVITY, "mCurrentFocus=null", POPUP_BLOCK))
        two_windows = POPUP_FOCUS + "\n" + "mCurrentFocus=Window{abc123 u0 other.window}"
        self.assertFalse(is_safe_foreground(ACTIVITY, "mCurrentFocus=null\n" + two_windows, POPUP_BLOCK))

    def test_popup_guard_checks_window_record_without_printing_it(self):
        class PopupDriver(Driver):
            def __init__(self):
                self.calls = []
                self.focus = POPUP_FOCUS
                self.next_focus = POPUP_FOCUS

            def run(self, *args):
                self.calls.append(args)
                if args == ("shell", "dumpsys", "activity", "activities"):
                    return ACTIVITY.encode()
                if args == ("shell", "dumpsys", "window"):
                    focus, self.focus = self.focus, self.next_focus
                    return focus.encode("utf-8")
                if args == ("shell", "dumpsys", "window", "windows"):
                    return POPUP_BLOCK.encode("utf-8")
                raise AssertionError("Unexpected ADB command")

        driver = PopupDriver()
        stdout, stderr = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
            driver.guard()
        self.assertEqual(stdout.getvalue(), "")
        self.assertEqual(stderr.getvalue(), "")
        self.assertIn(("shell", "dumpsys", "window", "windows"), driver.calls)
        changed = PopupDriver()
        changed.next_focus = "mCurrentFocus=Window{abc123 u0 other.window}"
        with self.assertRaisesRegex(AssertionError, "Debug SeamActivity is not"):
            changed.guard()

    def test_guard_uses_window_dump_and_does_not_print_unrelated_output(self):
        class ForegroundDriver(Driver):
            def __init__(self):
                self.calls = []
                self.window = ("mCurrentFocus=Window{def u0 "
                               "io.github.chhsiching.glmquotanotify.debug/"
                               "io.github.chhsiching.glmquotanotify.SeamActivity}\n"
                               "unrelated private content")

            def run(self, *args):
                self.calls.append(args)
                if args == ("shell", "dumpsys", "activity", "activities"):
                    return ("topResumedActivity=ActivityRecord{abc u0 "
                            "io.github.chhsiching.glmquotanotify.debug/"
                            "io.github.chhsiching.glmquotanotify.SeamActivity t1}").encode()
                if args == ("shell", "dumpsys", "window"):
                    return self.window.encode()
                raise AssertionError("Unexpected ADB command")

        driver = ForegroundDriver()
        stdout, stderr = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
            driver.guard()
            driver.window = "mCurrentFocus=Window{other.app private content}"
            with self.assertRaisesRegex(AssertionError, "Debug SeamActivity is not"):
                driver.guard()
        self.assertEqual(stdout.getvalue(), "")
        self.assertEqual(stderr.getvalue(), "")
        self.assertEqual(driver.calls, [
            ("shell", "dumpsys", "activity", "activities"), ("shell", "dumpsys", "window"),
            ("shell", "dumpsys", "activity", "activities"), ("shell", "dumpsys", "window"),
        ])

    def test_target_must_be_unique_enabled_and_have_nonempty_bounds(self):
        def nodes(*attributes):
            import xml.etree.ElementTree as ET
            return [ET.Element("node", attrs) for attrs in attributes]

        good = {"content-desc": "Settings", "enabled": "true", "bounds": "[10,20][110,80]"}
        self.assertEqual(target_center(nodes(good), "Settings"), (60, 50))
        with self.assertRaises(AssertionError):
            target_center(nodes(good, good), "Settings")
        with self.assertRaises(AssertionError):
            target_center(nodes({**good, "enabled": "false"}), "Settings")
        with self.assertRaises(AssertionError):
            target_center(nodes({**good, "bounds": "[0,0][0,0]"}), "Settings")

    def test_switch_uses_the_checkable_parent_of_the_labelled_icon(self):
        xml = '''<hierarchy>
          <node package="io.github.chhsiching.glmquotanotify.debug" bounds="[48,882][1152,1026]">
            <node package="io.github.chhsiching.glmquotanotify.debug" text="自动重置"
                  checkable="false" clickable="false" bounds="[96,922][264,985]" />
            <node package="io.github.chhsiching.glmquotanotify.debug" checkable="true"
                  checked="false" clickable="true" enabled="true" bounds="[984,882][1128,1026]">
              <node package="io.github.chhsiching.glmquotanotify.debug" content-desc="自动重置"
                    checkable="false" clickable="false" bounds="[1008,927][1104,981]" />
            </node>
          </node>
        </hierarchy>'''.encode("utf-8")
        switch = find_switch(parse_app_nodes(xml), "自动重置")
        self.assertEqual(switch.get("checked"), "false")
        self.assertEqual(node_center(switch), (1056, 954))

        class FixtureDriver(Driver):
            def __init__(self):
                self.xml = xml
                self.inputs = []

            def nodes(self):
                return parse_app_nodes(self.xml)

            def guard(self):
                pass

            def run(self, *args):
                self.inputs.append(args)

        driver = FixtureDriver()
        driver.checked("自动重置", False)
        driver.tap_switch("自动重置")
        self.assertEqual(driver.inputs, [("shell", "input", "tap", "1056", "954")])
        driver.xml = xml.replace(b'checked="false"', b'checked="true"')
        driver.checked("自动重置", True)

    def test_switch_rejects_ambiguous_or_foreign_ancestors(self):
        xml = '''<hierarchy>
          <node package="other.app" checkable="true" clickable="true" bounds="[0,0][10,10]">
            <node package="io.github.chhsiching.glmquotanotify.debug" content-desc="自动重置" />
          </node>
        </hierarchy>'''.encode("utf-8")
        self.assertIsNone(find_switch(parse_app_nodes(xml), "自动重置"))

        switch = '''<node package="io.github.chhsiching.glmquotanotify.debug"
                         checkable="true" clickable="true" content-desc="自动重置"
                         bounds="[0,0][10,10]"/>'''
        xml = ("<hierarchy>" + switch + switch + "</hierarchy>").encode("utf-8")
        with self.assertRaises(AssertionError):
            find_switch(parse_app_nodes(xml), "自动重置")


if __name__ == "__main__":
    unittest.main()
