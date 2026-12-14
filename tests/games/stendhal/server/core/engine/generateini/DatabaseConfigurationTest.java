package games.stendhal.server.core.engine.generateini;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DatabaseConfigurationTest {

	@Test
	public void writesTheDefaultAndCustomH2DatabasePaths() {
		assertEquals(h2Ini("~/stendhal/database/h2db"), new H2DatabaseConfiguration().toIni());

		final String path = "/opt/stendhalserver/data/database/h2db";
		assertEquals(h2Ini(path), new H2DatabaseConfiguration(path).toIni());
	}

	@Test
	public void writesMySqlConnectionSettings() {
		assertEquals(String.join(System.lineSeparator(),
				"database_adapter=marauroa.server.db.adapter.MySQLDatabaseAdapter",
				"jdbc_url=jdbc:mysql://host/db?useUnicode=yes&characterEncoding=UTF-8&serverTimezone=Europe/Warsaw",
				"jdbc_class=com.mysql.jdbc.Driver",
				"jdbc_user=user",
				"jdbc_pwd=password",
				""),
				new MySqlDatabaseConfiguration("host", "db", "user", "password").toIni());
	}

	private static String h2Ini(final String databasePath) {
		return String.join(System.lineSeparator(),
				"database_adapter=marauroa.server.db.adapter.H2DatabaseAdapter",
				"jdbc_url=jdbc:h2:" + databasePath + ";AUTO_RECONNECT=TRUE",
				"jdbc_class=org.h2.Driver",
				"");
	}
}
