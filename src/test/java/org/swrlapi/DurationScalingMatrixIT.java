package org.swrlapi;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.sqwrl.SQWRLQueryEngine;
import org.swrlapi.sqwrl.SQWRLResult;
import javax.xml.datatype.DatatypeFactory;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(Parameterized.class)
public class DurationScalingMatrixIT
{
  private final String operation, duration, factor, expected;
  public DurationScalingMatrixIT(String name, String operation, String duration, String factor, String expected) {
    this.operation = operation; this.duration = duration; this.factor = factor; this.expected = expected;
  }
  @Parameterized.Parameters(name = "{0}") public static Collection<Object[]> cases() {
    List<Object[]> rows = new ArrayList<>();
    for (boolean months : new boolean[]{true, false})
      for (boolean divide : new boolean[]{false, true})
        for (String sign : new String[]{"", "-"}) {
          String op = (divide ? "divide" : "multiply") + (months ? "YearMonthDuration" : "DayTimeDuration");
          String input = sign + (months ? "P4M" : "PT4S");
          String unit = months ? "M" : "S", prefix = months ? "P" : "PT";
          rows.add(new Object[]{op + sign + " finite", op, input, "2", sign + prefix + (divide ? "2" : "8") + unit});
          rows.add(new Object[]{op + sign + " negative", op, input, "-2", (sign.isEmpty() ? "-" : "") + prefix + (divide ? "2" : "8") + unit});
          for (String type : new String[]{"float", "double"})
            for (String value : new String[]{"0.0", "-0.0", "INF", "-INF", "NaN"}) {
              boolean infinite = value.endsWith("INF"), zero = value.endsWith("0.0");
              String answer = divide && infinite || !divide && zero ? prefix + "0" + unit : null;
              rows.add(new Object[]{op + sign + " " + value + " " + type, op, input, "\"" + value + "\"^^xsd:" + type, answer});
            }
          for (String type : new String[]{"float", "double"}) {
            rows.add(new Object[]{op + sign + " floating overflow " + type, op, input,
              "\"1e1000\"^^xsd:" + type, divide ? prefix + "0" + unit : null});
            rows.add(new Object[]{op + sign + " floating underflow " + type, op, input,
              "\"1e-1000\"^^xsd:" + type, divide ? null : prefix + "0" + unit});
          }
          rows.add(new Object[]{op + sign + " overflow", op, input,
            divide ? "0.000000000000000000000000000001" : "1000000000000000000000000000000", null});
        }
    for (boolean months : new boolean[]{true, false})
      for (boolean divide : new boolean[]{false, true})
        for (String value : new String[]{"INF", "-INF", "NaN"}) {
          String op = (divide ? "divide" : "multiply") + (months ? "YearMonthDuration" : "DayTimeDuration");
          String zero = months ? "P0M" : "PT0S";
          rows.add(new Object[]{op + " zero " + value, op, zero, "\"" + value + "\"^^xsd:double",
            divide && !value.equals("NaN") ? zero : null});
        }
    for (boolean months : new boolean[]{true, false})
      for (boolean divide : new boolean[]{false, true})
        for (String factor : new String[]{"2", "\"INF\"^^xsd:double"}) {
          String op = (divide ? "divide" : "multiply") + (months ? "YearMonthDuration" : "DayTimeDuration");
          rows.add(new Object[]{op + " wrong subtype " + factor, op, months ? "PT1S" : "P1M", factor, null});
        }
    assertEquals(156, rows.size());
    return rows;
  }
  @Test(timeout = 30000) public void scalingHasDefinedResultsOrArithmeticErrors() throws Exception {
    SQWRLQueryEngine engine = SWRLAPIFactory.createSQWRLQueryEngine(OWLManager.createOWLOntologyManager().createOntology());
    String query = "swrlb:" + operation + "(?r, \"" + duration + "\"^^xsd:duration, " + factor + ") -> sqwrl:select(?r)";
    if (expected == null) {
      try { engine.runSQWRLQuery("scale", query); fail("Expected an arithmetic error for " + query); }
      catch (Exception e) { assertTrue(e.toString(), messages(e).contains("Invalid duration arithmetic")); }
    } else {
      SQWRLResult result = engine.runSQWRLQuery("scale", query);
      assertTrue("expected exactly one result", result.next());
      assertEquals("xsd:duration", result.getLiteral("r").getDatatypePrefixedName());
      assertEquals(0, DatatypeFactory.newDefaultInstance().newDuration(expected).compare(
        DatatypeFactory.newDefaultInstance().newDuration(result.getLiteral("r").getDuration().getContent())));
      assertFalse(result.next());
    }
  }
  private static String messages(Throwable error) {
    StringBuilder text = new StringBuilder();
    for (Throwable e = error; e != null; e = e.getCause()) text.append(e.getMessage()).append('\n');
    return text.toString();
  }
}
