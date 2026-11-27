package org.swrlapi;

import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.sqwrl.SQWRLQueryEngine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Rule edits must invalidate compiled Drools rules even without a UI model listener. */
public class RuleEditingIT {
  private static final String NS = "urn:swrlapi:rule-edit#";

  private OWLOntology ontology() throws Exception {
    var manager = OWLManager.createOWLOntologyManager();
    var factory = manager.getOWLDataFactory();
    var ontology = manager.createOntology();
    for (String name : new String[]{"Person", "Adult", "Child"})
      manager.addAxiom(ontology, factory.getOWLDeclarationAxiom(factory.getOWLClass(IRI.create(NS + name))));
    manager.addAxiom(ontology, factory.getOWLClassAssertionAxiom(
      factory.getOWLClass(IRI.create(NS + "Person")), factory.getOWLNamedIndividual(IRI.create(NS + "alice"))));
    return ontology;
  }

  private SQWRLQueryEngine engine(OWLOntology ontology) {
    return SWRLAPIFactory.createSQWRLQueryEngine(ontology, SWRLAPIFactory.createIRIResolver(NS));
  }

  @Test public void ruleAddedAfterQueryIsUsedByInferenceAndQueries() throws Exception {
    var ontology = ontology();
    var engine = engine(ontology);
    assertEquals(0, engine.runSQWRLQuery("adults", "Adult(?p) -> sqwrl:select(?p)").getNumberOfRows());
    engine.createSWRLRule("classify", "Person(?p) -> Adult(?p)");
    engine.infer();
    var factory = ontology.getOWLOntologyManager().getOWLDataFactory();
    OWLClass adult = factory.getOWLClass(IRI.create(NS + "Adult"));
    OWLNamedIndividual alice = factory.getOWLNamedIndividual(IRI.create(NS + "alice"));
    assertTrue(ontology.containsAxiom(factory.getOWLClassAssertionAxiom(adult, alice)));
    assertEquals(1, engine.runSQWRLQuery("adults").getNumberOfRows());
  }

  @Test public void replacingAndDeletingRulesCannotReuseStaleCompiledDefinitions() throws Exception {
    var engine = engine(ontology());
    engine.createSWRLRule("classify", "Person(?p) -> Adult(?p)");
    engine.createSQWRLQuery("adults", "Adult(?p) -> sqwrl:select(?p)");
    engine.createSQWRLQuery("children", "Child(?p) -> sqwrl:select(?p)");
    assertEquals(1, engine.runSQWRLQuery("adults").getNumberOfRows());
    engine.replaceSWRLRule("classify", "classify", "Person(?p) -> Child(?p)", "", true);
    assertEquals(0, engine.runSQWRLQuery("adults").getNumberOfRows());
    assertEquals(1, engine.runSQWRLQuery("children").getNumberOfRows());
    engine.deleteSWRLRule("classify");
    assertEquals(0, engine.runSQWRLQuery("children").getNumberOfRows());
  }

  @Test public void modelProcessingMustNotHideRuleEditsFromTheEngine() throws Exception {
    var engine = engine(ontology());
    var model = SWRLAPIFactory.createSQWRLQueryEngineModel(engine);
    model.registerOntologyListener();
    try {
      assertEquals(0, engine.runSQWRLQuery("adults", "Adult(?p) -> sqwrl:select(?p)").getNumberOfRows());
      engine.createSWRLRule("classify", "Person(?p) -> Adult(?p)");
      assertEquals(1, engine.runSQWRLQuery("adults").getNumberOfRows());
      engine.deleteSWRLRule("classify");
      assertEquals(0, engine.runSQWRLQuery("adults").getNumberOfRows());
    } finally {
      model.unregisterOntologyListener();
    }
  }
}
