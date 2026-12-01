package com.bigdata.rdf.sail.webapp.client;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import junit.framework.TestCase;
import org.eclipse.jetty.client.HttpClient;

public class TestRemoteRepositoryManagerLifecycle extends TestCase {

    public void testCloseOwnedResources() throws Exception {
        final RemoteRepositoryManager manager = new RemoteRepositoryManager("http://localhost");
        final HttpClient client = manager.httpClient;
        final ExecutorService executor = (ExecutorService) manager.getExecutor();
        try {
            assertTrue(client.isRunning());
            manager.close();
            manager.close();
            assertTrue(client.isStopped());
            assertTrue(executor.isShutdown());
        } finally {
            manager.close();
        }
    }

    public void testCloseDoesNotCloseSharedResources() throws Exception {
        final HttpClient client = new HttpClient();
        final ExecutorService executor = Executors.newSingleThreadExecutor();
        client.start();
        try {
            final RemoteRepositoryManager manager =
                    new RemoteRepositoryManager("http://localhost", client, executor);
            manager.close();
            manager.close();
            assertTrue(client.isRunning());
            assertFalse(executor.isShutdown());
        } finally {
            executor.shutdownNow();
            client.stop();
        }
    }
}
