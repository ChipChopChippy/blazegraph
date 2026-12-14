package com.bigdata.journal;

import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import junit.framework.TestCase;

public class TestJournalVirtualExecutor extends TestCase {

    private Properties properties() {
        final Properties properties = new Properties();
        properties.setProperty(Journal.Options.BUFFER_MODE, BufferMode.Transient.toString());
        properties.setProperty(Journal.Options.HTTPD_PORT, "-1");
        properties.setProperty(Journal.Options.COLLECT_PLATFORM_STATISTICS, "false");
        properties.setProperty(Journal.Options.COLLECT_QUEUE_STATISTICS, "false");
        return properties;
    }

    public void testDefaultAndPlatformRollback() throws Exception {
        for (String value : new String[] { null, "false" }) {
            final Properties properties = properties();
            if (value != null) {
                properties.setProperty(Journal.Options.VIRTUAL_EXECUTOR, value);
            }
            final Journal journal = new Journal(properties);
            try {
                final ExecutorService executor = journal.getExecutorService();
                assertTrue(executor instanceof ThreadPoolExecutor);
                assertEquals(value == null, executor.submit(() -> Thread.currentThread().isVirtual())
                        .get(10, TimeUnit.SECONDS).booleanValue());
            } finally {
                journal.destroy();
            }
        }
    }

    public void testVirtualThreadsNestedTasksAndCancellation() throws Exception {
        final Properties properties = properties();
        properties.setProperty(Journal.Options.VIRTUAL_EXECUTOR, "true");
        final Journal journal = new Journal(properties);
        final ExecutorService executor = journal.getExecutorService();
        try {
            assertTrue(executor instanceof ThreadPoolExecutor);
            assertTrue(executor.submit(() -> {
                assertTrue(Thread.currentThread().isVirtual());
                return executor.submit(() -> Thread.currentThread().isVirtual())
                        .get(10, TimeUnit.SECONDS);
            }).get(10, TimeUnit.SECONDS));

            final CountDownLatch started = new CountDownLatch(1);
            final CountDownLatch interrupted = new CountDownLatch(1);
            final Future<?> future = executor.submit(() -> {
                started.countDown();
                try {
                    new CountDownLatch(1).await();
                } catch (InterruptedException e) {
                    interrupted.countDown();
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue(started.await(10, TimeUnit.SECONDS));
            assertTrue(future.cancel(true));
            assertTrue(interrupted.await(10, TimeUnit.SECONDS));
        } finally {
            journal.destroy();
        }
        assertTrue(executor.isShutdown());
    }

    public void testInvalidOptionRejected() {
        final Properties properties = properties();
        properties.setProperty(Journal.Options.VIRTUAL_EXECUTOR, "yes");
        try {
            new Journal(properties);
            fail("Expected an invalid virtual executor option to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains(Journal.Options.VIRTUAL_EXECUTOR));
        }
    }
}
