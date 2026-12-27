import unittest

from release_version import version_name


class ReleaseVersionTest(unittest.TestCase):
    def test_stable_bridge(self):
        self.assertEqual(version_name("stable", "63"), "0.2.63")

    def test_beta_name_preserves_separate_build_number(self):
        self.assertEqual(version_name("0.3.0-beta.1", "64"), "0.3.0-beta.1")

    def test_invalid_track_or_build(self):
        for track, build in [
            ("beta", "64"), ("0.3.0-beta.0", "64"), ("0.3.0", "64"),
            ("0.3.0-beta.1\nbad", "64"), ("stable", "0"),
            ("stable", "01"), ("stable", "1000000000"),
        ]:
            with self.subTest(track=track, build=build), self.assertRaises(ValueError):
                version_name(track, build)


if __name__ == "__main__":
    unittest.main()
