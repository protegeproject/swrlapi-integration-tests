package org.swrlapi;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.sqwrl.SQWRLResult;
import javax.xml.datatype.DatatypeFactory;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(Parameterized.class)
public class TemporalSubtractionMatrixIT
{
  private final String left, right, expected;
  public TemporalSubtractionMatrixIT(String name, String left, String right, String expected) {
    this.left = left; this.right = right; this.expected = expected;
  }
  @Parameterized.Parameters(name = "{0}") public static Collection<Object[]> cases() {
    return Arrays.asList(new Object[][]{
      {"spring elapsed hour", "2024-03-10T03:30:00-07:00", "2024-03-10T01:30:00-08:00", "PT1H"},
      {"fall repeated hour", "2024-11-03T01:30:00-08:00", "2024-11-03T01:30:00-07:00", "PT1H"},
      {"negative elapsed hour", "2024-11-03T01:30:00-07:00", "2024-11-03T01:30:00-08:00", "-PT1H"},
      {"same instant", "2024-01-01T14:00:00+02:00", "2024-01-01T12:00:00Z", "PT0S"},
      {"leap day and fractions", "2024-03-01T00:00:00.125Z", "2024-02-29T23:59:59.875Z", "PT0.25S"}
    });
  }
  @Test(timeout = 30000) public void registeredSubtractionMeasuresElapsedTime() throws Exception {
    SQWRLResult result = SWRLAPIFactory.createSQWRLQueryEngine(OWLManager.createOWLOntologyManager().createOntology())
      .runSQWRLQuery("elapsed", "swrlb:subtractDateTimesYieldingDayTimeDuration(?r, \"" + left
        + "\"^^xsd:dateTime, \"" + right + "\"^^xsd:dateTime) -> sqwrl:select(?r)");
    assertTrue(result.next());
    assertEquals("xsd:duration", result.getLiteral("r").getDatatypePrefixedName());
    assertEquals(0, DatatypeFactory.newDefaultInstance().newDuration(expected).compare(
      DatatypeFactory.newDefaultInstance().newDuration(result.getLiteral("r").getDuration().getContent())));
    assertFalse(result.next());
  }
}
