package org.swrlapi;

import org.junit.After;
import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.swrlapi.core.SWRLRuleEngine;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.owl2rl.OWL2RLNames.OWL2RLRule;
import java.util.*;
import static org.junit.Assert.*;

public class OWL2RLRemainingRulesIT
{
  private final OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
  private final OWLDataFactory df = manager.getOWLDataFactory();
  private final List<OWLReasoner> reasoners = new ArrayList<>();
  private OWLClass c(String name) { return df.getOWLClass(IRI.create("urn:rl#" + name)); }
  private OWLNamedIndividual i(String name) { return df.getOWLNamedIndividual(IRI.create("urn:rl#" + name)); }
  private OWLObjectProperty p(String name) { return df.getOWLObjectProperty(IRI.create("urn:rl#" + name)); }
  private OWLDataProperty d(String name) { return df.getOWLDataProperty(IRI.create("urn:rl#" + name)); }
  private OWLDatatype type(String name) { return df.getOWLDatatype(IRI.create("http://www.w3.org/2001/XMLSchema#" + name)); }
  private OWLLiteral l(String value, String type) { return df.getOWLLiteral(value, type(type)); }
  private OWLOntology ontology(OWLAxiom... axioms) throws Exception { return manager.createOntology(new HashSet<>(Arrays.asList(axioms))); }
  private OWLReasoner reasoner(OWLOntology ontology) {
    OWLReasoner r = SWRLAPIFactory.createSWRLRuleEngine(ontology).getOWLReasoner(); reasoners.add(r); return r;
  }
  @After public void dispose() { reasoners.forEach(OWLReasoner::dispose); }

  @Test public void chainsComposeInOrderAndReachFixpoint() throws Exception {
    OWLReasoner r = reasoner(ontology(
      df.getOWLSubPropertyChainOfAxiom(Arrays.asList(p("p"), p("q"), p("r")), p("s")),
      df.getOWLSubPropertyChainOfAxiom(Arrays.asList(p("s"), p("p")), p("t")),
      df.getOWLObjectPropertyAssertionAxiom(p("p"), i("a"), i("b")),
      df.getOWLObjectPropertyAssertionAxiom(p("q"), i("b"), i("c")),
      df.getOWLObjectPropertyAssertionAxiom(p("r"), i("c"), i("d")),
      df.getOWLObjectPropertyAssertionAxiom(p("p"), i("d"), i("e"))));
    assertTrue(r.getObjectPropertyValues(i("a"), p("s")).containsEntity(i("d")));
    assertTrue(r.getObjectPropertyValues(i("a"), p("t")).containsEntity(i("e")));
    assertFalse(r.getObjectPropertyValues(i("b"), p("s")).containsEntity(i("d")));
    assertFalse(r.getObjectPropertyValues(i("d"), p("s")).containsEntity(i("a")));
  }
  @Test public void chainRequiresConnectedEdges() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLSubPropertyChainOfAxiom(Arrays.asList(p("p"), p("q")), p("r")),
      df.getOWLObjectPropertyAssertionAxiom(p("p"), i("a"), i("b")),
      df.getOWLObjectPropertyAssertionAxiom(p("q"), i("c"), i("d"))));
    assertTrue(r.getObjectPropertyValues(i("a"), p("r")).isEmpty());
  }
  @Test public void inverseChainOperandsAndHeadReverseEdges() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLSubPropertyChainOfAxiom(Arrays.asList(p("p").getInverseProperty(), p("q")), p("r").getInverseProperty()),
      df.getOWLObjectPropertyAssertionAxiom(p("p"), i("b"), i("a")),
      df.getOWLObjectPropertyAssertionAxiom(p("q"), i("b"), i("c"))));
    assertTrue(r.getObjectPropertyValues(i("c"), p("r")).containsEntity(i("a")));
  }
  @Test public void removingChainRemovesItsConclusion() throws Exception {
    OWLAxiom chain = df.getOWLSubPropertyChainOfAxiom(Arrays.asList(p("p"), p("q")), p("r"));
    OWLOntology o = ontology(chain, df.getOWLObjectPropertyAssertionAxiom(p("p"), i("a"), i("b")), df.getOWLObjectPropertyAssertionAxiom(p("q"), i("b"), i("c")));
    OWLReasoner r = reasoner(o);
    assertTrue(r.getObjectPropertyValues(i("a"), p("r")).containsEntity(i("c")));
    manager.removeAxiom(o, chain);
    assertTrue(r.getObjectPropertyValues(i("a"), p("r")).isEmpty());
  }
  private OWLOntology keyOntology(boolean missing, OWLLiteral second) throws Exception {
    OWLOntology o = ontology(df.getOWLHasKeyAxiom(c("Person"), p("parent"), d("number")),
      df.getOWLClassAssertionAxiom(c("Person"), i("a")), df.getOWLClassAssertionAxiom(c("Person"), i("b")),
      df.getOWLObjectPropertyAssertionAxiom(p("parent"), i("a"), i("parent")),
      df.getOWLDataPropertyAssertionAxiom(d("number"), i("a"), l("01", "integer")),
      df.getOWLDataPropertyAssertionAxiom(d("number"), i("b"), second));
    if (!missing) manager.addAxiom(o, df.getOWLObjectPropertyAssertionAxiom(p("parent"), i("b"), i("parent")));
    return o;
  }
  @Test public void mixedKeyUsesSharedValuesAcrossNumericDatatypes() throws Exception {
    OWLOntology o = keyOntology(false, l("1.0", "decimal"));
    manager.addAxiom(o, df.getOWLDataPropertyAssertionAxiom(d("number"), i("a"), l("2", "integer")));
    assertTrue(reasoner(o).getSameIndividuals(i("a")).contains(i("b")));
  }
  @Test public void keyRequiresEveryProperty() throws Exception { assertFalse(reasoner(keyOntology(true, l("1", "int"))).getSameIndividuals(i("a")).contains(i("b"))); }
  @Test public void keyDoesNotMatchDifferentValues() throws Exception { assertFalse(reasoner(keyOntology(false, l("2", "int"))).getSameIndividuals(i("a")).contains(i("b"))); }
  @Test public void keyRequiresBothClassMemberships() throws Exception {
    OWLOntology o = keyOntology(false, l("1", "int"));
    manager.removeAxiom(o, df.getOWLClassAssertionAxiom(c("Person"), i("b")));
    assertFalse(reasoner(o).getSameIndividuals(i("a")).contains(i("b")));
  }
  @Test public void emptyKeyEquatesClassMembers() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLHasKeyAxiom(c("Singleton"), Collections.emptySet()),
      df.getOWLClassAssertionAxiom(c("Singleton"), i("a")), df.getOWLClassAssertionAxiom(c("Singleton"), i("b"))));
    assertTrue(r.getSameIndividuals(i("a")).contains(i("b")));
  }
  @Test public void keyRespectsLanguageTags() throws Exception {
    OWLOntology o = ontology(df.getOWLHasKeyAxiom(c("Person"), d("name")),
      df.getOWLClassAssertionAxiom(c("Person"), i("a")), df.getOWLClassAssertionAxiom(c("Person"), i("b")),
      df.getOWLDataPropertyAssertionAxiom(d("name"), i("a"), df.getOWLLiteral("chat", "en")),
      df.getOWLDataPropertyAssertionAxiom(d("name"), i("b"), df.getOWLLiteral("chat", "fr")));
    assertFalse(reasoner(o).getSameIndividuals(i("a")).contains(i("b")));
  }
  @Test public void invalidIntegerValueIsInconsistent() throws Exception {
    assertFalse(reasoner(ontology(df.getOWLDataPropertyAssertionAxiom(d("n"), i("a"), l("256", "unsignedByte")))).isConsistent());
  }
  @Test public void invalidDateTimeIsInconsistent() throws Exception {
    assertFalse(reasoner(ontology(df.getOWLDataPropertyAssertionAxiom(d("n"), i("a"), l("2026-02-30T12:00:00Z", "dateTime")))).isConsistent());
  }
  @Test public void rangeChecksValueInsteadOfLexicalDatatype() throws Exception {
    assertTrue(reasoner(ontology(df.getOWLDataPropertyRangeAxiom(d("n"), type("byte")),
      df.getOWLDataPropertyAssertionAxiom(d("n"), i("a"), l("127.0", "decimal")))).isConsistent());
    assertFalse(reasoner(ontology(df.getOWLDataPropertyRangeAxiom(d("n"), type("byte")),
      df.getOWLDataPropertyAssertionAxiom(d("n"), i("a"), l("128", "integer")))).isConsistent());
  }
  @Test public void allValuesFromChecksDatatypeMembership() throws Exception {
    assertFalse(reasoner(ontology(df.getOWLClassAssertionAxiom(df.getOWLDataAllValuesFrom(d("n"), type("integer")), i("a")),
      df.getOWLDataPropertyAssertionAxiom(d("n"), i("a"), l("1.5", "decimal")))).isConsistent());
  }
  @Test public void customDatatypeIsNotRejected() throws Exception {
    assertTrue(reasoner(ontology(df.getOWLDataPropertyAssertionAxiom(d("n"), i("a"),
      df.getOWLLiteral("custom", df.getOWLDatatype(IRI.create("urn:custom")))))).isConsistent());
  }
  @Test public void chainSelectionIsHonoredByRuleEngine() throws Exception {
    OWLOntology o = ontology(df.getOWLSubPropertyChainOfAxiom(Arrays.asList(p("p"), p("q")), p("r")),
      df.getOWLObjectPropertyAssertionAxiom(p("p"), i("a"), i("b")), df.getOWLObjectPropertyAssertionAxiom(p("q"), i("b"), i("c")));
    SWRLRuleEngine engine = SWRLAPIFactory.createSWRLRuleEngine(o);
    engine.getOWL2RLEngine().disableRules(OWL2RLRule.PRP_SPO2); engine.infer();
    OWLAxiom expected = df.getOWLObjectPropertyAssertionAxiom(p("r"), i("a"), i("c"));
    assertFalse(o.containsAxiom(expected));
    engine.getOWL2RLEngine().enableRules(OWL2RLRule.PRP_SPO2); engine.infer();
    assertTrue(o.containsAxiom(expected));
  }
  @Test public void intersectionRangeChecksEveryDatatype() throws Exception {
    assertFalse(reasoner(ontology(df.getOWLDataPropertyRangeAxiom(d("n"), df.getOWLDataIntersectionOf(type("integer"), type("positiveInteger"))),
      df.getOWLDataPropertyAssertionAxiom(d("n"), i("a"), l("0", "int")))).isConsistent());
    assertTrue(reasoner(ontology(df.getOWLDataPropertyRangeAxiom(d("n"), df.getOWLDataIntersectionOf(type("integer"), type("positiveInteger"))),
      df.getOWLDataPropertyAssertionAxiom(d("n"), i("a"), l("1", "int")))).isConsistent());
  }
  @Test public void keyRuleSelectionIsHonored() throws Exception {
    OWLOntology o = keyOntology(false, l("1", "int"));
    SWRLRuleEngine engine = SWRLAPIFactory.createSWRLRuleEngine(o);
    engine.getOWL2RLEngine().disableRules(OWL2RLRule.PRP_KEY); engine.infer();
    assertFalse(o.containsAxiom(df.getOWLSameIndividualAxiom(i("a"), i("b"))));
    engine.getOWL2RLEngine().enableRules(OWL2RLRule.PRP_KEY); engine.infer();
    assertTrue(o.containsAxiom(df.getOWLSameIndividualAxiom(i("a"), i("b"))));
  }

  @Test public void inverseKeyAndInferredSameAsParticipateInFixpoint() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLHasKeyAxiom(c("Person"), p("parent").getInverseProperty()),
      df.getOWLClassAssertionAxiom(c("Person"), i("a")), df.getOWLClassAssertionAxiom(c("Person"), i("b")),
      df.getOWLObjectPropertyAssertionAxiom(p("parent"), i("v1"), i("a")),
      df.getOWLObjectPropertyAssertionAxiom(p("parent"), i("v2"), i("b")), df.getOWLSameIndividualAxiom(i("v1"), i("v2"))));
    assertTrue("asserted equality", r.getSameIndividuals(i("v1")).contains(i("v2")));
    assertTrue("sameAs edge replacement", r.getObjectPropertyValues(i("v1"), p("parent")).containsEntity(i("b")));
    assertTrue("inverse key", r.getSameIndividuals(i("a")).contains(i("b")));
  }

  @Test public void propertiesInKeyClassExpressionAreNotKeyOperands() throws Exception {
    OWLClassExpression keyClass = df.getOWLObjectSomeValuesFrom(p("parent"), df.getOWLThing());
    OWLReasoner r = reasoner(ontology(df.getOWLHasKeyAxiom(keyClass, d("number")),
      df.getOWLClassAssertionAxiom(keyClass, i("a")), df.getOWLClassAssertionAxiom(keyClass, i("b")),
      df.getOWLDataPropertyAssertionAxiom(d("number"), i("a"), l("1", "int")),
      df.getOWLDataPropertyAssertionAxiom(d("number"), i("b"), l("1.0", "decimal"))));
    assertTrue(r.getSameIndividuals(i("a")).contains(i("b")));
  }

}
