package org.swrlapi;

import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.ui.dialog.SWRLRuleEngineDialogManager;
import org.swrlapi.ui.view.queries.SQWRLQueriesView;
import org.swrlapi.ui.view.queries.SQWRLResultView;

import javax.swing.*;
import java.awt.*;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class QueryResultViewIT
{
  @Test public void runRefreshesAnOpenResultAfterEditingAndHandlesEmptyResults() throws Exception
  {
    SwingUtilities.invokeAndWait(() -> {
      try {
        var engine = SWRLAPIFactory.createSQWRLQueryEngine(OWLManager.createOWLOntologyManager().createOntology());
        engine.createSQWRLQuery("sum", "swrlb:add(?sum, 2, 3) -> sqwrl:select(?sum)");
        var model = SWRLAPIFactory.createSQWRLQueryEngineModel(engine);
        var dialogs = (SWRLRuleEngineDialogManager)Proxy.newProxyInstance(getClass().getClassLoader(),
          new Class<?>[]{SWRLRuleEngineDialogManager.class},
          (proxy, method, args) -> { throw new AssertionError("Query execution must not open a dialog"); });
        var view = new SQWRLQueriesView(model, dialogs);
        view.initialize();
        model.updateModel();
        run(view);
        SQWRLResultView result = components(view, SQWRLResultView.class).get(0);
        JTable table = components(result, JTable.class).get(0);
        assertEquals(1, table.getRowCount());
        assertEquals("5", table.getValueAt(0, 0));

        engine.replaceSWRLRule("sum", "sum", "swrlb:add(?sum, 4, 3) -> sqwrl:select(?sum)", "", true);
        model.updateModel();
        run(view);
        assertSame("Keep the user's existing result tab", result, components(view, SQWRLResultView.class).get(0));
        assertEquals("7", table.getValueAt(0, 0));
        assertEquals("Result creation must not duplicate Run controls", 1,
          components(view, JButton.class).stream().filter(button -> "Run".equals(button.getText())).count());

        engine.replaceSWRLRule("sum", "sum", "swrlb:add(?sum, 6, 3) -> sqwrl:select(?sum, 6)", "", true);
        model.updateModel();
        run(view);
        assertEquals(2, table.getColumnCount());
        assertEquals("9", table.getValueAt(0, 0));
        assertEquals("6", table.getValueAt(0, 1));

        engine.replaceSWRLRule("sum", "sum", "swrlb:equal(1, 2) -> sqwrl:select(1)", "", true);
        model.updateModel();
        run(view);
        assertTrue("Empty results must remove the old result tab", components(view, SQWRLResultView.class).isEmpty());

        engine.replaceSWRLRule("sum", "sum", "swrlb:add(?sum, 2, 3) -> sqwrl:select(?sum)", "", true);
        model.updateModel();
        run(view);
        assertEquals(1, components(view, SQWRLResultView.class).size());
        assertEquals("5", components(components(view, SQWRLResultView.class).get(0), JTable.class).get(0).getValueAt(0, 0));
      } catch (Exception e) {
        throw new AssertionError(e);
      }
    });
  }

  private static void run(Container view)
  {
    JTable rules = components(view, JTable.class).stream().filter(table -> table.getColumnCount() > 2).findFirst().get();
    assertEquals(1, rules.getRowCount());
    rules.setRowSelectionInterval(0, 0);
    JButton run = components(view, JButton.class).stream().filter(button -> "Run".equals(button.getText())).findFirst().get();
    assertTrue(run.isEnabled());
    run.doClick();
  }

  private static <T> List<T> components(Container root, Class<T> type)
  {
    List<T> result = new ArrayList<>();
    for (Component component : root.getComponents()) {
      if (type.isInstance(component)) result.add(type.cast(component));
      if (component instanceof Container) result.addAll(components((Container)component, type));
    }
    return result;
  }
}
