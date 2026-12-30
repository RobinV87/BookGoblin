"""Pure XML selector regressions; no Android device needed."""
import unittest
import xml.etree.ElementTree as ET
from test_signed_upgrade import app_nodes, bounds, label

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

if __name__ == "__main__":
    unittest.main()
