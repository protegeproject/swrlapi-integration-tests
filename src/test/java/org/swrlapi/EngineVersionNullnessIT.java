package org.swrlapi;

import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.sqwrl.SQWRLQueryEngine;
import org.swrlapi.sqwrl.SQWRLResult;
import static org.junit.Assert.*;

public class EngineVersionNullnessIT
{
  @Test public void developmentArtifactsReportVersionAndStillExecuteQueries() throws Exception {
    SQWRLQueryEngine engine = SWRLAPIFactory.createSQWRLQueryEngine(
      OWLManager.createOWLOntologyManager().createOntology());
    String version = engine.getTargetQueryEngineVersion();
    assertNotNull(version);
    assertFalse(version.trim().isEmpty());
    assertEquals(version, engine.getSWRLRuleEngine().getRuleEngineVersion());
    SQWRLResult result = engine.runSQWRLQuery("versionSmoke", "swrlb:add(?sum, 2, 3) -> sqwrl:select(?sum)");
    assertTrue(result.next());
    assertEquals(java.math.BigInteger.valueOf(5), result.getLiteral(0).getInteger());
    assertFalse(result.next());
  }
}
