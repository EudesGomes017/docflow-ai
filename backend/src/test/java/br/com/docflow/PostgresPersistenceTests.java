package br.com.docflow;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"persistence", "test"})
class PostgresPersistenceTests {

    private static final String ADMIN = "docflow_admin";
    private static final String MIGRATOR = "docflow_migrator";
    private static final String RUNTIME = "docflow_runtime";
    private static final String ADMIN_PASSWORD = UUID.randomUUID().toString();
    private static final String MIGRATION_PASSWORD = UUID.randomUUID().toString();
    private static final String RUNTIME_PASSWORD = UUID.randomUUID().toString();
    private static final UUID TENANT_A = UUID.randomUUID();
    private static final UUID TENANT_B = UUID.randomUUID();

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:0.8.2-pg17-bookworm").asCompatibleSubstituteFor("postgres"))
            .withDatabaseName("app_db")
            .withUsername(ADMIN)
            .withPassword(ADMIN_PASSWORD)
            .withEnv("DOCFLOW_DB_MIGRATION_PASSWORD", MIGRATION_PASSWORD)
            .withEnv("DOCFLOW_DB_RUNTIME_PASSWORD", RUNTIME_PASSWORD)
            .withCopyFileToContainer(
                    MountableFile.forHostPath("infra/postgres/10-docflow-bootstrap.sh", 0644),
                    "/docker-entrypoint-initdb.d/10-docflow-bootstrap.sh");

    @LocalServerPort
    private int port;

    private JdbcTemplate runtime;
    private TransactionTemplate transactions;

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("DOCFLOW_DB_URL", POSTGRES::getJdbcUrl);
        registry.add("DOCFLOW_DB_MIGRATION_PASSWORD", () -> MIGRATION_PASSWORD);
        registry.add("DOCFLOW_DB_RUNTIME_PASSWORD", () -> RUNTIME_PASSWORD);
    }

    private static void createTestFixture() {
        var migrator = directConnection(MIGRATOR, MIGRATION_PASSWORD);
        migrator.execute("""
                CREATE TABLE app.rls_fixture (
                    tenant_id uuid NOT NULL,
                    id uuid NOT NULL,
                    embedding extensions.vector(3) NOT NULL,
                    PRIMARY KEY (tenant_id, id)
                )
                """);
        migrator.execute("ALTER TABLE app.rls_fixture ENABLE ROW LEVEL SECURITY");
        migrator.execute("ALTER TABLE app.rls_fixture FORCE ROW LEVEL SECURITY");
        migrator.execute("""
                CREATE POLICY tenant_scope ON app.rls_fixture TO docflow_runtime
                    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
                    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
                """);
        migrator.execute("GRANT SELECT, INSERT ON app.rls_fixture TO docflow_runtime");
    }

    @BeforeEach
    void configureRuntime(@Autowired DataSource dataSource) {
        runtime = new JdbcTemplate(dataSource);
        transactions = new TransactionTemplate(new JdbcTransactionManager(dataSource));
    }

    @Test
    @DisplayName("A aplicação usa a conta de execução e aplica as migrations do Liquibase em ordem")
    void startsWithRuntimeRoleAndAppliesLiquibaseChangesets() {
        assertThat(runtime.queryForObject("SELECT current_user", String.class)).isEqualTo(RUNTIME);
        assertThat(runtime.queryForObject("SHOW timezone", String.class)).isEqualTo("UTC");

        var migrator = directConnection(MIGRATOR, MIGRATION_PASSWORD);
        assertThat(migrator.queryForList("""
                SELECT id FROM docflow_meta.databasechangelog ORDER BY orderexecuted
                """, String.class)).containsExactly("001-application-schema", "002-vector-extension", "003-spring-session");
        assertThat(runtime.queryForObject("""
                SELECT n.nspname FROM pg_extension e JOIN pg_namespace n ON n.oid = e.extnamespace
                 WHERE e.extname = 'vector'
                """, String.class)).isEqualTo("extensions");
    }

    @Test
    @DisplayName("A conta de execução não pode elevar privilégios nem alterar o schema")
    void runtimeCannotEscalateOrModifySchema() {
        assertThat(runtime.queryForObject("""
                SELECT rolsuper OR rolbypassrls OR rolcreaterole OR rolcreatedb OR rolreplication
                  FROM pg_roles WHERE rolname = current_user
                """, Boolean.class)).isFalse();
        assertThat(runtime.queryForObject(
                "SELECT pg_has_role(current_user, 'docflow_migrator', 'MEMBER')", Boolean.class)).isFalse();
        assertThat(runtime.queryForObject(
                "SELECT has_schema_privilege(current_user, 'app', 'CREATE')", Boolean.class)).isFalse();
        assertThat(runtime.queryForObject(
                "SELECT has_database_privilege(current_user, current_database(), 'TEMP')", Boolean.class)).isFalse();
        assertThatThrownBy(() -> runtime.execute("CREATE TABLE app.denied (id uuid)"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> runtime.queryForList("SELECT id FROM docflow_meta.databasechangelog"))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("O banco isola os tenants e limpa o contexto após commit e rollback")
    void isolatesTenantsAndClearsContextOnCommitAndRollback() {
        createTestFixture();
        var backend = transactions.execute(status -> {
            setTenant(TENANT_A);
            insert(TENANT_A, "[1,2,3]");
            assertThat(runtime.queryForObject("""
                    SELECT embedding <-> CAST(? AS extensions.vector) FROM app.rls_fixture
                    """, Double.class, "[1,2,4]")).isEqualTo(1.0);
            return runtime.queryForObject("SELECT pg_backend_pid()", Integer.class);
        });

        transactions.executeWithoutResult(status -> {
            assertThat(runtime.queryForObject("SELECT pg_backend_pid()", Integer.class)).isEqualTo(backend);
            assertNoTenantContext();
            setTenant(TENANT_B);
            insert(TENANT_B, "[9,8,7]");
            assertThat(runtime.queryForList("SELECT tenant_id FROM app.rls_fixture", UUID.class))
                    .containsExactly(TENANT_B);
            status.setRollbackOnly();
        });

        transactions.executeWithoutResult(status -> {
            assertThat(runtime.queryForObject("SELECT pg_backend_pid()", Integer.class)).isEqualTo(backend);
            assertNoTenantContext();
            setTenant(TENANT_B);
            assertThat(runtime.queryForList("SELECT tenant_id FROM app.rls_fixture", UUID.class)).isEmpty();
        });

        assertThatThrownBy(() -> transactions.executeWithoutResult(status -> {
            setTenant(TENANT_B);
            insert(TENANT_A, "[0,0,0]");
        })).isInstanceOf(DataAccessException.class)
                .hasRootCauseInstanceOf(java.sql.SQLException.class)
                .rootCause().hasMessageContaining("row-level security");
    }

    @Test
    @DisplayName("A indisponibilidade do banco afeta a prontidão e preserva a verificação de vida")
    void readinessDependsOnDatabaseButLivenessDoesNot() throws Exception {
        assertHealth("readiness", 200, "UP");
        assertHealth("liveness", 200, "UP");

        var admin = directConnection(ADMIN, ADMIN_PASSWORD);
        admin.execute("ALTER ROLE docflow_runtime NOLOGIN");
        try {
            admin.queryForList("""
                    SELECT pg_terminate_backend(pid, 5000) FROM pg_stat_activity
                    WHERE datname = current_database() AND usename = 'docflow_runtime'
                    """);
            assertHealth("readiness", 503, "DOWN");
            assertHealth("liveness", 200, "UP");
        } finally {
            admin.execute("ALTER ROLE docflow_runtime LOGIN");
        }
        assertHealth("readiness", 200, "UP");
    }

    private void assertNoTenantContext() {
        assertThat(runtime.queryForObject("""
                SELECT nullif(current_setting('app.tenant_id', true), '')
                """, String.class)).isNull();
        assertThat(runtime.queryForList("SELECT tenant_id FROM app.rls_fixture", UUID.class)).isEmpty();
    }

    private void setTenant(UUID tenant) {
        runtime.queryForObject("SELECT set_config('app.tenant_id', ?, true)", String.class, tenant.toString());
    }

    private void insert(UUID tenant, String vector) {
        runtime.update("INSERT INTO app.rls_fixture VALUES (?, ?, CAST(? AS extensions.vector))",
                tenant, UUID.randomUUID(), vector);
    }

    private static JdbcTemplate directConnection(String user, String password) {
        return new JdbcTemplate(new DriverManagerDataSource(POSTGRES.getJdbcUrl(), user, password));
    }

    private void assertHealth(String group, int code, String status) throws Exception {
        var request = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + port + "/actuator/health/" + group))
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();
        try (var client = HttpClient.newHttpClient()) {
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertThat(response.statusCode()).isEqualTo(code);
            assertThat(response.body()).isEqualTo("{\"status\":\"" + status + "\"}");
        }
    }
}
