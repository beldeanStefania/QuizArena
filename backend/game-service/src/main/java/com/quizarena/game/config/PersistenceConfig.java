package com.quizarena.game.config;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;
import java.util.Properties;

@Configuration
@EnableJpaRepositories("com.quizarena.game.repository")
@EnableTransactionManagement(proxyTargetClass = true)
public class PersistenceConfig {
    @Bean
    public DataSource dataSource(Environment environment) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl(environment.getRequiredProperty("DB_URL"));
        dataSource.setUsername(environment.getRequiredProperty("DB_USER"));
        dataSource.setPassword(environment.getRequiredProperty("DB_PASSWORD"));
        return dataSource;
    }

    @Bean
    public LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
        // Upgrade existing development data before Hibernate adds the non-null scoring flag.
        new org.springframework.jdbc.core.JdbcTemplate(dataSource).execute("""
                DO $migration$
                BEGIN
                  IF to_regclass('game_question') IS NOT NULL AND NOT EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_schema = current_schema()
                      AND table_name = 'game_question' AND column_name = 'scored'
                  ) THEN
                    ALTER TABLE game_question ADD COLUMN scored BOOLEAN NOT NULL DEFAULT FALSE;
                    UPDATE game_question q SET scored = TRUE
                    FROM game_session s
                    WHERE q.game_session_id = s.id
                      AND (q.sequence_number < s.current_question_index
                        OR s.status IN ('QUESTION_CLOSED', 'LEADERBOARD', 'FINISHED'));
                  END IF;
                END
                $migration$
                """);
        LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(dataSource);
        factory.setPackagesToScan("com.quizarena.game.model");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());

        Properties properties = new Properties();
        properties.setProperty("hibernate.hbm2ddl.auto", "update");
        properties.setProperty("hibernate.hbm2ddl.halt_on_error", "true");
        factory.setJpaProperties(properties);
        return factory;
    }

    @Bean
    public PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
        return new JpaTransactionManager(entityManagerFactory);
    }
}
