package org.swrlapi;

import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.sqwrl.SQWRLResult;
import javax.xml.datatype.DatatypeFactory;
import static org.junit.Assert.*;

public class DurationArithmeticIT
{
  private void result(String call, String expected) throws Exception {
    SQWRLResult result = SWRLAPIFactory.createSQWRLQueryEngine(OWLManager.createOWLOntologyManager().createOntology())
      .runSQWRLQuery("duration", "swrlb:" + call + " -> sqwrl:select(?r)");
    assertTrue(result.next());
    assertEquals(0, DatatypeFactory.newDefaultInstance().newDuration(expected).compare(
      DatatypeFactory.newDefaultInstance().newDuration(result.getLiteral("r").getDuration().getContent())));
    assertFalse(result.next());
  }
  @Test public void monthAddition() throws Exception { result("addYearMonthDurations(?r, \"P11M\"^^xsd:duration, \"P2M\"^^xsd:duration)", "P1Y1M"); }
  @Test public void monthSubtraction() throws Exception { result("subtractYearMonthDurations(?r, \"P1M\"^^xsd:duration, \"P1Y\"^^xsd:duration)", "-P11M"); }
  @Test public void monthMultiplication() throws Exception { result("multiplyYearMonthDuration(?r, \"P1Y\"^^xsd:duration, 1.5)", "P1Y6M"); }
  @Test public void monthDivision() throws Exception { result("divideYearMonthDuration(?r, \"P1Y\"^^xsd:duration, 2)", "P6M"); }
  @Test public void secondAddition() throws Exception { result("addDayTimeDurations(?r, \"PT59.5S\"^^xsd:duration, \"PT1S\"^^xsd:duration)", "PT1M0.5S"); }
  @Test public void secondSubtraction() throws Exception { result("subtractDayTimeDurations(?r, \"PT0.5S\"^^xsd:duration, \"PT1M\"^^xsd:duration)", "-PT59.5S"); }
  @Test public void secondMultiplication() throws Exception { result("multiplyDayTimeDuration(?r, \"P1D\"^^xsd:duration, -1.5)", "-P1DT12H"); }
  @Test public void secondDivision() throws Exception { result("divideDayTimeDuration(?r, \"PT1S\"^^xsd:duration, 4)", "PT0.25S"); }
  @Test public void fractionalSecondsSurviveInputAndOutput() throws Exception { result("divideDayTimeDuration(?r, \"PT0.125S\"^^xsd:duration, 5)", "PT0.025S"); }

  @Test public void timeSubtractionUsesTypedTimesAndOffsets() throws Exception { result("subtractTimes(?r, \"10:00:00+02:00\"^^xsd:time, \"08:00:00Z\"^^xsd:time)", "PT0S"); }
  @Test public void dateSubtractionCrossesLeapDay() throws Exception { result("subtractDates(?r, \"2024-03-01Z\"^^xsd:date, \"2024-02-28Z\"^^xsd:date)", "P2D"); }

}
