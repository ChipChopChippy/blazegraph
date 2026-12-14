package com.bigdata.rdf.sail;

import java.util.Properties;
import java.util.concurrent.TimeUnit;

import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.query.QueryLanguage;
import org.eclipse.rdf4j.query.TupleQueryResult;
import org.eclipse.rdf4j.repository.RepositoryConnection;

import com.bigdata.journal.BufferMode;
import com.bigdata.journal.Journal;
import com.bigdata.rdf.axioms.NoAxioms;
import com.bigdata.rdf.store.AbstractTripleStore;

import junit.framework.TestCase;

public class TestEmbeddedVirtualExecutor extends TestCase {

    public void testQueriesWithBothExecutorModes() throws Exception {
        for (boolean virtual : new boolean[] { false, true }) {
            final Properties properties = new Properties();
            properties.setProperty(Journal.Options.BUFFER_MODE, BufferMode.Transient.toString());
            properties.setProperty(Journal.Options.VIRTUAL_EXECUTOR, Boolean.toString(virtual));
            properties.setProperty(Journal.Options.HTTPD_PORT, "-1");
            properties.setProperty(Journal.Options.COLLECT_PLATFORM_STATISTICS, "false");
            properties.setProperty(Journal.Options.COLLECT_QUEUE_STATISTICS, "false");
            properties.setProperty(AbstractTripleStore.Options.AXIOMS_CLASS, NoAxioms.class.getName());
            properties.setProperty(BigdataSail.Options.TRUTH_MAINTENANCE, "false");
            properties.setProperty(AbstractTripleStore.Options.TEXT_INDEX, "false");
            final BigdataSail sail = new BigdataSail(properties);
            final BigdataSailRepository repository = new BigdataSailRepository(sail);
            repository.init();
            try {
                assertEquals(virtual, sail.getIndexManager().getExecutorService()
                        .submit(() -> Thread.currentThread().isVirtual()).get(10, TimeUnit.SECONDS)
                        .booleanValue());
                final ValueFactory values = repository.getValueFactory();
                try (RepositoryConnection connection = repository.getConnection()) {
                    connection.begin();
                    connection.add(values.createIRI("urn:subject"), values.createIRI("urn:name"),
                            values.createLiteral("Alice"));
                    connection.commit();
                }
                try (RepositoryConnection connection = repository.getReadOnlyConnection();
                        TupleQueryResult result = connection.prepareTupleQuery(QueryLanguage.SPARQL,
                                "SELECT ?name WHERE { <urn:subject> <urn:name> ?name }").evaluate()) {
                    assertTrue(result.hasNext());
                    assertEquals("Alice", result.next().getValue("name").stringValue());
                    assertFalse(result.hasNext());
                }
            } finally {
                repository.shutDown();
            }
        }
    }
}
