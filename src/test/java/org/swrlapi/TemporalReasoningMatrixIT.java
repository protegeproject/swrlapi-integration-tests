package org.swrlapi;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.swrlapi.factory.SWRLAPIFactory;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(Parameterized.class)
public class TemporalReasoningMatrixIT
{
  private final String left, right;
  private final boolean equal, different;
  public TemporalReasoningMatrixIT(String name, String left, String right, boolean equal, boolean different) {
    this.left = left; this.right = right; this.equal = equal; this.different = different;
  }
  @Parameterized.Parameters(name = "{0}") public static Collection<Object[]> cases() {
    return Arrays.asList(new Object[][]{
      {"spring same instant", "2024-03-10T01:30:00-08:00", "2024-03-10T09:30:00Z", true, false},
      {"spring elapsed hour", "2024-03-10T01:30:00-08:00", "2024-03-10T03:30:00-07:00", false, true},
      {"fall repeated hour", "2024-11-03T01:30:00-07:00", "2024-11-03T01:30:00-08:00", false, true},
      {"timezone absent is undecided", "2024-03-10T01:30:00", "2024-03-10T01:30:00Z", false, false},
      {"timezone absent but separated", "2024-03-10T01:30:00", "2024-03-12T01:30:00Z", false, true},
      {"both timezone absent", "2024-03-10T01:30:00", "2024-03-10T01:30:00.0", true, false},
      {"fraction beyond milliseconds", "2024-01-01T12:00:00.123456Z", "2024-01-01T12:00:00.123457Z", false, true},
      {"fraction normalization", "2024-01-01T12:00:00.123456Z", "2024-01-01T14:00:00.1234560+02:00", true, false},
      {"year beyond Date range", "300000000-01-01T12:00:00Z", "300000000-01-01T14:00:00+02:00", true, false},
      {"offset limit", "2024-01-02T00:00:00+14:00", "2024-01-01T10:00:00Z", true, false}
    });
  }
  @Test public void temporalValueSemanticsReachEntailmentAndConsistency() throws Exception {
    OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
    OWLDataFactory df = manager.getOWLDataFactory();
    OWLDatatype type = df.getOWLDatatype(IRI.create("http://www.w3.org/2001/XMLSchema#dateTime"));
    OWLNamedIndividual a = df.getOWLNamedIndividual(IRI.create("urn:time#a"));
    OWLDataProperty p = df.getOWLDataProperty(IRI.create("urn:time#p"));
    OWLLiteral first = df.getOWLLiteral(left, type), second = df.getOWLLiteral(right, type);
    OWLDataPropertyAssertionAxiom assertion = df.getOWLDataPropertyAssertionAxiom(p, a, second);
    OWLOntology ontology = manager.createOntology(new HashSet<>(Arrays.asList(
      df.getOWLFunctionalDataPropertyAxiom(p), df.getOWLDataPropertyAssertionAxiom(p, a, first))));
    OWLReasoner reasoner = SWRLAPIFactory.createSWRLRuleEngine(ontology).getOWLReasoner();
    try {
      assertTrue(reasoner.isConsistent());
      assertEquals(equal, reasoner.isEntailed(assertion));
      manager.addAxiom(ontology, assertion);
      assertEquals(!different, reasoner.isConsistent());
      manager.removeAxiom(ontology, assertion);
      assertTrue(reasoner.isConsistent());
      assertEquals(Collections.singleton(first), reasoner.getDataPropertyValues(a, p));
      OWLAxiom negative = df.getOWLNegativeDataPropertyAssertionAxiom(p, a, second);
      manager.addAxiom(ontology, negative);
      assertEquals(!equal, reasoner.isConsistent());
      manager.removeAxiom(ontology, negative);
      assertTrue(reasoner.isConsistent());
    } finally { reasoner.dispose(); }
  }
}
