package com.bigdata.bop.engine;

import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import com.bigdata.bop.BOp;
import com.bigdata.bop.BOpEvaluationContext;
import com.bigdata.bop.IBindingSet;
import com.bigdata.bop.NV;
import com.bigdata.bop.PipelineOp;
import com.bigdata.bop.ap.Predicate;
import com.bigdata.bop.bindingSet.ListBindingSet;
import com.bigdata.bop.bset.StartOp;
import com.bigdata.bop.solutions.SliceOp;
import com.bigdata.journal.BufferMode;
import com.bigdata.journal.Journal;

import junit.framework.TestCase;

public class TestImplicitQueryIds extends TestCase {

    public void testSpecifiedAndGeneratedIdsForBothEvalOverloads() throws Exception {
        final Properties properties = new Properties();
        properties.setProperty(Journal.Options.BUFFER_MODE, BufferMode.Transient.toString());
        properties.setProperty(Journal.Options.HTTPD_PORT, "-1");
        properties.setProperty(Journal.Options.COLLECT_PLATFORM_STATISTICS, "false");
        properties.setProperty(Journal.Options.COLLECT_QUEUE_STATISTICS, "false");
        final Journal journal = new Journal(properties);
        final QueryEngine engine = new QueryEngine(journal);
        try {
            engine.init();
            for (boolean arrayInput : new boolean[] { false, true }) {
                final UUID specifiedId = UUID.randomUUID();
                final IRunningQuery specified = eval(engine, query(specifiedId), arrayInput);
                assertEquals(specifiedId, specified.getQueryId());
                specified.get();

                final IRunningQuery generated = eval(engine, query(null), arrayInput);
                assertNotNull(generated.getQueryId());
                assertEquals(4, generated.getQueryId().version());
                assertFalse(specifiedId.equals(generated.getQueryId()));
                generated.get();
            }
        } finally {
            engine.shutdownNow();
            journal.destroy();
        }
    }

    private PipelineOp query(final UUID queryId) {
        final Map<String, Object> annotations = NV.asMap(new NV[] {
                new NV(Predicate.Annotations.BOP_ID, 1),
                new NV(SliceOp.Annotations.EVALUATION_CONTEXT, BOpEvaluationContext.CONTROLLER),
                new NV(QueryEngine.Annotations.CHUNK_HANDLER, StandaloneChunkHandler.TEST_INSTANCE)
        });
        if (queryId != null)
            annotations.put(QueryEngine.Annotations.QUERY_ID, queryId);
        return new StartOp(new BOp[] {}, annotations);
    }

    private IRunningQuery eval(final QueryEngine engine, final PipelineOp query,
            final boolean arrayInput) throws Exception {
        if (arrayInput)
            return engine.eval(query, new IBindingSet[] { new ListBindingSet() }, null);
        return engine.eval(query, new ListBindingSet());
    }
}
