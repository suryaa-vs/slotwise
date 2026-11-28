
package com.suryaa.slotwise;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"app.jwt.secret=VGhpc0lzQVNlY3VyZVRlc3RTZWNyZXRLZXlGb3JTbG90V2lzZQ==",
		"app.jwt.expiration=86400000"
})
class SlotwiseApplicationTests {

	@Test
	void contextLoads() {
	}

}
