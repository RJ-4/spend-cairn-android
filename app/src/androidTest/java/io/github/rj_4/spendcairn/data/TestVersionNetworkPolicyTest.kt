package io.github.rj_4.spendcairn.data

import android.security.NetworkSecurityPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Asks Android where the test version may use plain HTTP. The real version is checked by the
 * `checkHttpsOnly` Gradle task.
 */
class TestVersionNetworkPolicyTest {
    private val policy = NetworkSecurityPolicy.getInstance()

    /**
     * Checks that plain HTTP is allowed to the PC.
     *
     * @throws AssertionError if the PC is blocked.
     */
    @Test
    fun plainHttpIsAllowedToThePc() {
        assertTrue(policy.isCleartextTrafficPermitted("10.0.2.2"))
        assertTrue(policy.isCleartextTrafficPermitted("localhost"))
    }

    /**
     * Checks that plain HTTP is refused everywhere else.
     *
     * @throws AssertionError if plain HTTP is allowed anywhere else.
     */
    @Test
    fun plainHttpIsRefusedEverywhereElse() {
        for (host in listOf("example.com", "server.invalid", "192.168.1.10", "10.0.2.3")) {
            assertFalse(host, policy.isCleartextTrafficPermitted(host))
        }
    }
}
