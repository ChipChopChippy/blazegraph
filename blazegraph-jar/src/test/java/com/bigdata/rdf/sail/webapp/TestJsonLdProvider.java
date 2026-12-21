package com.bigdata.rdf.sail.webapp;

import java.io.StringReader;

import jakarta.json.Json;
import jakarta.json.spi.JsonProvider;
import jakarta.json.stream.JsonParser;

import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;

import junit.framework.TestCase;

public class TestJsonLdProvider extends TestCase {

    public void testJsonLdParsing() throws Exception {
        assertEquals("org.eclipse.parsson.JsonProviderImpl",
                JsonProvider.provider().getClass().getName());

        final String json = "{\"@id\":\"urn:subject\","
                + "\"urn:predicate\":[{\"@value\":\"value\"}]}";
        final Model model = Rio.parse(new StringReader(json), "urn:base:", RDFFormat.JSONLD);
        assertEquals(1, model.size());
    }

    public void testJsonReaderRejectsExcessiveNesting() {
        final StringBuilder json = new StringBuilder();
        for (int i = 0; i < 2000; i++)
            json.append('[');
        json.append('0');
        for (int i = 0; i < 2000; i++)
            json.append(']');

        try (JsonParser parser = Json.createParser(new StringReader(json.toString()))) {
            while (parser.hasNext())
                parser.next();
            fail("Expected deeply nested JSON to be rejected");
        } catch (RuntimeException expected) {
            assertTrue(expected.getMessage().contains("too deeply nested"));
        }
    }
}
