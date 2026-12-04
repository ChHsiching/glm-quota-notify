import unittest

from device_gestures import is_safe_foreground, parse_app_nodes, target_center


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


if __name__ == "__main__":
    unittest.main()
