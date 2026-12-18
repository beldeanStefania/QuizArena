#!/bin/bash
set -euo pipefail

python3 -m zipfile -c /tmp/game-report.zip /opt/game-report/handler.py
awslocal lambda create-function \
  --function-name quizarena-game-report \
  --runtime python3.12 \
  --handler handler.handler \
  --role arn:aws:iam::000000000000:role/quizarena-lambda \
  --zip-file fileb:///tmp/game-report.zip \
  --timeout 15 \
  --memory-size 128
awslocal lambda wait function-active-v2 --function-name quizarena-game-report
