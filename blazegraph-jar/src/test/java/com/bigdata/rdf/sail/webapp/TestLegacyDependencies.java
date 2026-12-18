package com.bigdata.rdf.sail.webapp;

import com.bigdata.blueprints.BigdataGraphConfiguration;
import com.tinkerpop.rexster.config.GraphConfiguration;

import junit.framework.TestCase;

public class TestLegacyDependencies extends TestCase {

    public void testRexsterConfigurationAndLoggingBridge() {
        assertTrue(new BigdataGraphConfiguration() instanceof GraphConfiguration);
        assertNotNull(org.apache.log4j.Logger.getLogger(TestLegacyDependencies.class));
    }

    public void testVulnerableLegacyImplementationsAreAbsent() throws Exception {
        for (String className : new String[] {
                "org.apache.log4j.net.SocketServer",
                "org.apache.log4j.net.JMSAppender",
                "org.apache.log4j.jdbc.JDBCAppender",
                "org.codehaus.jackson.map.ObjectMapper",
                "com.sun.jersey.api.json.JSONConfiguration"
        }) {
            try {
                Class.forName(className);
                fail("Unexpected legacy class: " + className);
            } catch (ClassNotFoundException expected) {
            }
        }
    }
}
