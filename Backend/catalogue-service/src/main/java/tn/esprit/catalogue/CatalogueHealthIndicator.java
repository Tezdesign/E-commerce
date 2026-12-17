package tn.esprit.catalogue;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

@Component
public class CatalogueHealthIndicator implements HealthIndicator {

	private final DataSource dataSource;

	public CatalogueHealthIndicator(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	@Override
	public Health health() {
		try (Connection connection = dataSource.getConnection()) {
			if (!connection.isValid(2)) {
				return Health.down().withDetail("message", "La base du Catalogue ne repond pas").build();
			}
			return Health.up()
					.withDetail("base", String.valueOf(connection.getCatalog()))
					.withDetail("message", "Le Catalogue est pret")
					.build();
		} catch (SQLException e) {
			return Health.down(e).withDetail("message", "Connexion a la base impossible").build();
		}
	}
}
