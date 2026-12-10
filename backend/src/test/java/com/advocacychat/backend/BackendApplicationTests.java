package com.advocacychat.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:advocacy-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"storage.s3.create-bucket=false",
		"storage.s3.endpoint=http://localhost:9000",
		"storage.s3.access-key=test",
		"storage.s3.secret-key=test"
})
class BackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
