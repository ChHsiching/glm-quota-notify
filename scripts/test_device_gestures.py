import contextlib
import io
import unittest

from device_gestures import Driver, find_switch, is_safe_foreground, node_center, parse_app_nodes, target_center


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
