package org.swrlapi;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.sqwrl.SQWRLResult;
import javax.xml.datatype.*;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(Parameterized.class)
public class CalendarArithmeticMatrixIT
{
  private final String operation, type, input, duration, expected;
  public CalendarArithmeticMatrixIT(String name, String operation, String type, String input, String duration, String expected) {
    this.operation = operation; this.type = type; this.input = input; this.duration = duration; this.expected = expected;
  }
  private static Object[] row(String op, String type, String input, String duration, String expected) {
    return new Object[]{op + " " + input + " " + duration, op, type, input, duration, expected};
  }
  @Parameterized.Parameters(name = "{0}") public static Collection<Object[]> cases() {
    List<Object[]> rows = new ArrayList<>();
    for (String zone : new String[]{"Z", "+14:00", "-08:00", ""}) {
      rows.add(row("addYearMonthDurationToDateTime", "dateTime", "2024-01-31T23:30:00.125" + zone, "P1M", "2024-02-29T23:30:00.125" + zone));
      rows.add(row("subtractYearMonthDurationFromDateTime", "dateTime", "2024-03-31T02:30:00" + zone, "P1M", "2024-02-29T02:30:00" + zone));
      rows.add(row("addDayTimeDurationToDateTime", "dateTime", "2024-03-10T01:30:00" + zone, "PT2H", "2024-03-10T03:30:00" + zone));
      rows.add(row("subtractDayTimeDurationFromDateTime", "dateTime", "2024-11-03T02:30:00" + zone, "PT2H", "2024-11-03T00:30:00" + zone));
      rows.add(row("addYearMonthDurationToDate", "date", "2023-01-31" + zone, "P1M", "2023-02-28" + zone));
      rows.add(row("subtractYearMonthDurationFromDate", "date", "2024-02-29" + zone, "P1Y", "2023-02-28" + zone));
      rows.add(row("addDayTimeDurationToDate", "date", "2024-11-03" + zone, "P1D", "2024-11-04" + zone));
      rows.add(row("subtractDayTimeDurationFromDate", "date", "2024-03-11" + zone, "P1D", "2024-03-10" + zone));
      rows.add(row("addDayTimeDurationToTime", "time", "23:59:59.125" + zone, "PT0.875S", "00:00:00" + zone));
      rows.add(row("subtractDayTimeDurationFromTime", "time", "00:00:00.125" + zone, "PT0.25S", "23:59:59.875" + zone));
    }
    rows.add(row("addDayTimeDurationToDateTime", "dateTime", "2024-02-29T23:59:59.123456Z", "PT0.000001S", "2024-02-29T23:59:59.123457Z"));
    rows.add(row("addYearMonthDurationToDateTime", "dateTime", "12000-01-31T12:00:00Z", "P1M", "12000-02-29T12:00:00Z"));
    rows.add(row("addDayTimeDurationToDateTime", "dateTime", "2024-03-10T03:30:00-08:00", "-PT2H", "2024-03-10T01:30:00-08:00"));
    rows.add(row("subtractDayTimeDurationFromDate", "date", "2024-01-01Z", "-P1D", "2024-01-02Z"));
    for (String type : new String[]{"DateTime", "Date", "Time"})
      for (boolean subtract : new boolean[]{false, true}) {
        String input = type.equals("DateTime") ? "2024-01-01T00:00:00Z" : type.equals("Date") ? "2024-01-01Z" : "12:00:00Z";
        String datatype = Character.toLowerCase(type.charAt(0)) + type.substring(1);
        String op = (subtract ? "subtractDayTimeDurationFrom" : "addDayTimeDurationTo") + type;
        rows.add(row(op, datatype, input, "P1M", null));
        if (!type.equals("Time")) {
          rows.add(row((subtract ? "subtractYearMonthDurationFrom" : "addYearMonthDurationTo") + type,
            datatype, input, "PT0.001S", null));
          rows.add(row(op, datatype, input, "PT100000000000000000S", null));
        }
      }
    rows.add(row("addDayTimeDurationToTime", "time", "00:00:00Z", "PT100000000000000000S", "09:46:40Z"));
    rows.add(row("subtractDayTimeDurationFromTime", "time", "00:00:00Z", "PT100000000000000000S", "14:13:20Z"));
    rows.add(row("addDayTimeDurationToDateTime", "dateTime", "2000-01-01T12:00:00Z", "P3652425D", "12000-01-01T12:00:00Z"));
    rows.add(row("subtractDayTimeDurationFromDateTime", "dateTime", "12000-01-01T12:00:00Z", "P3652425D", "2000-01-01T12:00:00Z"));
    assertEquals(62, rows.size());
    return rows;
  }
  @Test(timeout = 30000) public void calendarArithmeticPreservesFieldsPrecisionAndTimezone() throws Exception {
    org.swrlapi.sqwrl.SQWRLQueryEngine engine = SWRLAPIFactory.createSQWRLQueryEngine(OWLManager.createOWLOntologyManager().createOntology());
    String query = "swrlb:" + operation + "(?r, \"" + input + "\"^^xsd:" + type + ", \"" + duration + "\"^^xsd:duration) -> sqwrl:select(?r)";
    if (expected == null) {
      try { engine.runSQWRLQuery("calendar", query); fail("Expected a calendar arithmetic error"); }
      catch (Exception e) { assertTrue(e.toString(), e.getMessage().contains("Invalid calendar arithmetic")); }
      return;
    }
    SQWRLResult result = engine.runSQWRLQuery("calendar", query);
    assertTrue("expected exactly one result", result.next());
    assertEquals("xsd:" + type, result.getLiteral("r").getDatatypePrefixedName());
    XMLGregorianCalendar actual = DatatypeFactory.newDefaultInstance().newXMLGregorianCalendar(result.getLiteral("r").getOWLLiteral().getLiteral());
    XMLGregorianCalendar wanted = DatatypeFactory.newDefaultInstance().newXMLGregorianCalendar(expected);
    assertEquals("timezone must be preserved, including its absence", wanted.getTimezone(), actual.getTimezone());
    assertEquals(expected + " vs " + actual, DatatypeConstants.EQUAL, wanted.compare(actual));
    assertFalse(result.next());
  }
}
