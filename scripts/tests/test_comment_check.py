from __future__ import annotations

import importlib.util
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location("comment_check", REPO_ROOT / "scripts" / "ci" / "comment-check.py")
checker = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(checker)


class CommentCheckTest(unittest.TestCase):
    def test_the_repository_has_no_comments(self):
        self.assertEqual([], checker.violations(REPO_ROOT))

    def test_kotlin_line_block_and_doc_comments_are_found(self):
        text = "/** doc */\nclass A {\n    val a = 1 // tail\n    /* block */ val b = 2\n}\n"
        self.assertEqual([1, 3, 4], checker.kotlin_comment_lines(text))

    def test_kotlin_strings_templates_and_chars_are_not_comments(self):
        text = (
            'val url = "https://coffee.example.com/*"\n'
            'val mime = "image/*"\n'
            'val t = "${ "a" + "//" }"\n'
            'val raw = """\n    // text\n"""\n'
            "val slash = '/'\n"
        )
        self.assertEqual([], checker.kotlin_comment_lines(text))

    def test_a_comment_inside_a_template_expression_is_found(self):
        self.assertEqual([1], checker.kotlin_comment_lines('val t = "${ 1 /* one */ }"\n'))

    def test_xml_comments_are_found(self):
        self.assertEqual([2], checker.xml_comment_lines('<resources>\n    <!-- note -->\n</resources>\n'))

    def test_python_comments_and_docstrings_are_found_but_not_the_shebang(self):
        text = '#!/usr/bin/env python3\n"""Module."""\nx = "# not a comment"  # tail\n\n\ndef f():\n    """Doc."""\n    return 1\n'
        self.assertEqual([2, 3, 7], checker.python_comment_lines(text))

    def test_shell_comment_lines_are_found_but_not_the_shebang(self):
        self.assertEqual([2], checker.shell_comment_lines("#!/usr/bin/env bash\n# note\necho \"#1\"\n"))


if __name__ == "__main__":
    unittest.main()
