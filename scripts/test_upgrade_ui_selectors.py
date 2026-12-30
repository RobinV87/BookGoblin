"""Pure XML selector regressions; no Android device needed."""
import unittest
import xml.etree.ElementTree as ET
from unittest.mock import patch
from test_signed_upgrade import app_nodes, bounds, label, artwork_notice_later, check_ui

class UpgradeSelectorsTest(unittest.TestCase):
    def test_only_bookgoblin_nodes_with_positive_bounds_are_eligible(self):
        tree = ET.fromstring('<hierarchy>'
            '<node package="android" text="Library" bounds="[0,0][100,100]"/>'
            '<node package="com.bookgoblin" text="Library" bounds="[0,10][100,50]"/>'
            '<node package="com.bookgoblin" text="Clipped" bounds="[0,0][0,0]"/>'
            '<node package="com.bookgoblin" content-desc="Upgrade Fixture Alpha" bounds="[0,50][100,100]"/>'
            '</hierarchy>')
        nodes = app_nodes(tree)
        self.assertEqual(["Library", "Upgrade Fixture Alpha"], [label(n).strip() for n in nodes])
        self.assertEqual((0,10,100,50), bounds(nodes[0]))

    def test_artwork_notice_blocks_title_until_dismissed(self):
        def tree(*labels):
            root = ET.Element("hierarchy")
            for index, text in enumerate(labels):
                ET.SubElement(root, "node", package="com.bookgoblin", text=text,
                              bounds=f"[0,{index * 40}][100,{index * 40 + 40}]")
            return root
        # Labels captured in the failed API 35 baseline run 52850589552.
        blocked = tree("My library", "1 titles in your collection", "Missing book covers (1)",
                       "Later", "Find covers", "1 of 1 books")
        visible = tree("My library", "1 of 1 books", "Upgrade Fixture Alpha")
        later = artwork_notice_later(app_nodes(blocked))
        self.assertIsNotNone(later)
        self.assertIsNone(artwork_notice_later(app_nodes(tree("Later", "Other prompt"))))
        with patch("test_signed_upgrade.dump", side_effect=[blocked, visible]), \
             patch("test_signed_upgrade.tap") as tap, \
             patch("test_signed_upgrade.time.sleep"):
            check_ui("baseline")
            tap.assert_called_once_with(later)

if __name__ == "__main__":
    unittest.main()
