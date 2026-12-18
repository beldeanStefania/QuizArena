"""Stateless AWS Lambda function; receives only a completed game's summary."""


def handler(event, context):
    if event.get("status") != "FINISHED":
        raise ValueError("A report requires a finished game")
    participants = event.get("participants")
    if not isinstance(participants, list):
        raise ValueError("participants must be a list")
    leaderboard = sorted(
        participants,
        key=lambda player: (-player["score"], player["display_name"]),
    )
    return {
        "game_id": event["game_id"],
        "room_code": event["room_code"],
        "player_count": len(leaderboard),
        "question_count": event["current_question_index"] + 1,
        "leaderboard": [
            {"rank": index + 1, **player}
            for index, player in enumerate(leaderboard)
        ],
        "generated_by": "AWS Lambda / quizarena-game-report",
    }
