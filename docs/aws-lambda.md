# Deploy the report function to real AWS Lambda

Local Compose uses **LocalStack's AWS Lambda emulator**, including runtime execution.
This is not a claim that a function has been deployed to AWS. For a cloud FaaS demo,
deploy the same handler with AWS CLI credentials authorized to create Lambda functions.
AWS usage can incur charges.

1. Use an AWS IAM execution role trusted by `lambda.amazonaws.com`, with the
   `AWSLambdaBasicExecutionRole` policy (logging only; this function accesses no databases).
2. Package the handler and deploy it. Replace the example role ARN with your own role:

```sh
cd functions/game-report
python3 -m zipfile -c /tmp/quizarena-game-report.zip handler.py
aws lambda create-function \
  --function-name quizarena-game-report \
  --runtime python3.12 \
  --handler handler.handler \
  --role arn:aws:iam::YOUR_ACCOUNT_ID:role/quizarena-report-execution \
  --zip-file fileb:///tmp/quizarena-game-report.zip \
  --timeout 15 --memory-size 128
aws lambda wait function-active-v2 --function-name quizarena-game-report
```

For updates, use `aws lambda update-function-code` with the same zip.
The **Analytics Service caller** needs `lambda:InvokeFunction` restricted to this function ARN.
The execution role and caller role are different identities.

3. For Analytics Service, remove `LAMBDA_ENDPOINT` so the AWS SDK uses AWS's endpoint,
   set `AWS_REGION` to the function's region, and remove Compose's dummy `test` credentials.
   Use the AWS SDK default credentials chain (prefer a workload/IAM role); do not put real
   credentials in source files or commit them. Create a private Compose override or deploy
   analytics to an AWS environment with an attached role. The SDK also supports
   temporary credentials using `AWS_SESSION_TOKEN`.
4. Finish a QuizArena game and fetch `/api/analytics/games/{id}/report`. Inspect CloudWatch
   logs and Lambda invocation metrics to demonstrate that actual FaaS execution happened.
5. Remove unused cloud resources after the demonstration.

The function receives an immutable completed-game view and returns a ranked JSON report.
It is stateless and deployed independently from the Java services. Lambda owns scheduling,
runtime/container lifecycle and scaling. It is not a continuously running "report microservice".
The function is deterministic: retries for the same summary are safe.
