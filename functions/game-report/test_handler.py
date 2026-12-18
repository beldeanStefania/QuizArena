import unittest
from handler import handler


class ReportTest(unittest.TestCase):
    def test_orders_players_and_counts_questions(self):
        result = handler({
            "status": "FINISHED", "game_id": "game", "room_code": "ROOM",
            "current_question_index": 2,
            "participants": [
                {"display_name": "Bob", "score": 1},
                {"display_name": "Alice", "score": 2},
            ],
        }, None)
        self.assertEqual(result["question_count"], 3)
        self.assertEqual(result["leaderboard"][0]["display_name"], "Alice")
        self.assertEqual(result["leaderboard"][0]["rank"], 1)

    def test_rejects_unfinished_game(self):
        with self.assertRaises(ValueError):
            handler({"status": "QUESTION_ACTIVE"}, None)


if __name__ == "__main__":
    unittest.main()
