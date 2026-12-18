package ir.msi;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/** The API description is for staff only: nobody else can read it, not even a signed-in student. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiDocsFlowTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void onlyStaffCanReadTheApiDescriptionAndSwaggerUi() throws Exception {
        TestBrowser visitor = new TestBrowser(port);
        assertThat(visitor.get("/v3/api-docs").statusCode()).isEqualTo(401);
        assertThat(visitor.get("/swagger-ui/index.html").statusCode()).isEqualTo(401);

        TestBrowser student = signedIn(null);
        assertThat(student.get("/v3/api-docs").statusCode()).isEqualTo(403);

        TestBrowser owner = signedIn("OWNER");
        var docs = owner.get("/v3/api-docs");
        assertThat(docs.statusCode()).isEqualTo(200);
        assertThat(docs.body()).contains("MSI API").contains("/api/catalog").contains("/api/courses/{id}/wallet-purchase");
        assertThat(owner.get("/swagger-ui/index.html").statusCode()).isEqualTo(200);
    }

    private TestBrowser signedIn(String role) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        int digits = ThreadLocalRandom.current().nextInt(10_000_000);
        String credentials = "{\"phone\":\"0937%07d\",\"password\":\"a-good-password\"}".formatted(digits);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (role != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    role, "+98937%07d".formatted(digits));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
