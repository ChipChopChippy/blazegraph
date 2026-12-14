package com.bigdata.rdf.sail.webapp;

import junit.framework.TestCase;

public class TestServerRuntime extends TestCase {

    public void testSupportedVersions() {
        ServerRuntime.requireVersion(25);
        ServerRuntime.requireVersion(26);
        ServerRuntime.requireVersion(27);
    }

    public void testOlderVersionIsRejected() {
        try {
            ServerRuntime.requireVersion(24);
            fail("Expected Java 24 to be rejected");
        } catch (IllegalStateException ex) {
            assertEquals("Blazegraph server requires Java 25 or later; running Java 24",
                    ex.getMessage());
        }
    }

    public void testWebApplicationRejectsUnsupportedRuntime() {
        if (Runtime.version().feature() >= 25)
            return;
        try {
            new BigdataRDFServletContextListener().contextInitialized(null);
            fail("Expected the web application to reject the runtime");
        } catch (IllegalStateException ex) {
            assertTrue(ex.getMessage().contains("requires Java 25 or later"));
        }
    }
}
