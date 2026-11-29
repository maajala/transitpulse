package ca.maajala.transitpulse.delay;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;

class RouteNamesTest {

    @Test
    void readsCsvSkippingCommentsAndHeader() {
        String csv = """
                # a comment
                route_id,short_name,long_name
                3016,99,Mainline
                2999,17,Woodlawn Watson

                """;
        RouteNames names = RouteNames.fromCsv(new ByteArrayResource(csv.getBytes(StandardCharsets.UTF_8)));

        assertThat(names.size()).isEqualTo(2);
        assertThat(names.lookup("2999")).contains(new RouteNames.Name("17", "Woodlawn Watson"));
        assertThat(names.lookup("3022")).isEmpty();
    }

    @Test
    void bundledGuelphFileCoversTheLiveRoutes() {
        RouteNames names = RouteNames.fromCsv(new ClassPathResource("routes/guelph-route-names.csv"));

        assertThat(names.size()).isEqualTo(22);
        assertThat(names.lookup("3016")).contains(new RouteNames.Name("99", "Mainline"));
        assertThat(names.lookup("2991")).contains(new RouteNames.Name("1", "Edinburgh College"));
    }
}
