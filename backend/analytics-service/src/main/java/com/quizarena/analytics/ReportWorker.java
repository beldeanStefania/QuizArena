package com.quizarena.analytics;

import com.quizarena.platform.ApiAuthFilter;
import com.quizarena.platform.Json;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import java.net.URI;
import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public class ReportWorker implements DisposableBean {
    private static final Logger LOG = Logger.getLogger(ReportWorker.class.getName());
    private final JdbcTemplate jdbc;
    private final LambdaClient lambda;

    public ReportWorker(JdbcTemplate jdbc, AnalyticsStore store) {
        this.jdbc = jdbc;
        var builder = LambdaClient.builder().region(Region.of(ApiAuthFilter.required("AWS_REGION")));
        String endpoint = System.getenv("LAMBDA_ENDPOINT");
        if (endpoint != null && !endpoint.isBlank()) {
            builder.endpointOverride(URI.create(endpoint));
        }
        lambda = builder.build();
    }

    @Scheduled(fixedDelay = 15_000)
    public void generate() {
        jdbc.query("SELECT game_id, summary FROM game_report WHERE report IS NULL AND attempts < 5",
                result -> {
                    String gameId = result.getString("game_id");
                    try {
                        var response = lambda.invoke(InvokeRequest.builder()
                                .functionName("quizarena-game-report")
                                .payload(SdkBytes.fromUtf8String(result.getString("summary"))).build());
                        if (response.functionError() != null || response.statusCode() != 200) {
                            throw new IllegalStateException("Lambda failed: " + response.payload().asUtf8String());
                        }
                        String report = response.payload().asUtf8String();
                        if (!Json.read(report).hasNonNull("leaderboard")) {
                            throw new IllegalStateException("Invalid report returned by Lambda");
                        }
                        jdbc.update("UPDATE game_report SET report = ?, error = NULL WHERE game_id = ?",
                                report, gameId);
                    } catch (RuntimeException exception) {
                        LOG.log(Level.WARNING, "Report generation failed for " + gameId, exception);
                        jdbc.update("UPDATE game_report SET attempts = attempts + 1, error = ? WHERE game_id = ?",
                                exception.getMessage(), gameId);
                    }
                });
    }

    @Override
    public void destroy() {
        lambda.close();
    }
}
