package org.swrlapi;

import java.util.*;
import org.junit.After;
import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.core.SWRLRuleEngine;
import org.swrlapi.owl2rl.OWL2RLNames.OWL2RLRule;
import org.semanticweb.owlapi.vocab.OWLFacet;
import static org.junit.Assert.*;

public class DatatypeConformanceIT
{
  private final OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
  private final OWLDataFactory df = manager.getOWLDataFactory();
  private final List<OWLReasoner> reasoners = new ArrayList<>();
  private final OWLNamedIndividual a = df.getOWLNamedIndividual(IRI.create("urn:dt#a"));
  private final OWLDataProperty p = df.getOWLDataProperty(IRI.create("urn:dt#p"));
  private final OWLDataProperty q = df.getOWLDataProperty(IRI.create("urn:dt#q"));
  private OWLDatatype type(String name) { return df.getOWLDatatype(IRI.create("http://www.w3.org/2001/XMLSchema#" + name)); }
  private OWLLiteral l(String value, String type) { return df.getOWLLiteral(value, type(type)); }
  private OWLLiteral xml(String value) { return df.getOWLLiteral(value, df.getOWLDatatype(IRI.create("http://www.w3.org/1999/02/22-rdf-syntax-ns#XMLLiteral"))); }
  private OWLDataPropertyAssertionAxiom value(OWLLiteral literal) { return df.getOWLDataPropertyAssertionAxiom(p, a, literal); }
  private OWLOntology ontology(OWLAxiom... axioms) throws Exception { return manager.createOntology(new HashSet<>(Arrays.asList(axioms))); }
  private OWLReasoner reasoner(OWLOntology ontology) {
    OWLReasoner r = SWRLAPIFactory.createSWRLRuleEngine(ontology).getOWLReasoner(); reasoners.add(r); return r;
  }
  @After public void dispose() { reasoners.forEach(OWLReasoner::dispose); }

  @Test public void functionalPropertyChecksValuesAndRecoversAfterRemoval() throws Exception {
    OWLOntology o = ontology(df.getOWLFunctionalDataPropertyAxiom(p), value(l("01", "integer")), value(l("1.0", "decimal")));
    OWLReasoner r = reasoner(o);
    assertTrue(r.isConsistent());
    OWLAxiom conflict = value(l("2", "int")); manager.addAxiom(o, conflict);
    assertFalse(r.isConsistent());
    manager.removeAxiom(o, conflict);
    assertTrue(r.isConsistent());
    assertEquals(2, r.getDataPropertyValues(a, p).size());
  }
  @Test public void negativeAssertionUsesCrossDatatypeEquality() throws Exception {
    assertFalse(reasoner(ontology(value(l("01", "integer")), df.getOWLNegativeDataPropertyAssertionAxiom(p, a, l("1.0", "decimal")))).isConsistent());
    assertTrue(reasoner(ontology(value(l("01", "integer")), df.getOWLNegativeDataPropertyAssertionAxiom(p, a, l("2.0", "decimal")))).isConsistent());
  }
  @Test public void disjointPropertiesUseCrossDatatypeEquality() throws Exception {
    assertFalse(reasoner(ontology(df.getOWLDisjointDataPropertiesAxiom(p, q), value(l("01", "integer")),
      df.getOWLDataPropertyAssertionAxiom(q, a, l("1.0", "decimal")))).isConsistent());
    assertTrue(reasoner(ontology(df.getOWLDisjointDataPropertiesAxiom(p, q), value(l("01", "integer")),
      df.getOWLDataPropertyAssertionAxiom(q, a, l("2.0", "decimal")))).isConsistent());
  }
  @Test public void hasValueAndAssertionEntailmentUseValues() throws Exception {
    OWLClass c = df.getOWLClass(IRI.create("urn:dt#C"));
    OWLReasoner r = reasoner(ontology(df.getOWLSubClassOfAxiom(df.getOWLDataHasValue(p, l("1.0", "decimal")), c), value(l("01", "integer"))));
    assertTrue(r.getTypes(a, false).containsEntity(c));
    assertTrue(r.isEntailed(value(l("1.0", "decimal"))));
    assertFalse(r.isEntailed(value(l("2.0", "decimal"))));
    assertEquals(new HashSet<>(Arrays.asList(l("01", "integer"), l("1.0", "decimal"))), r.getDataPropertyValues(a, p));
    OWLReasoner assertionOnly = reasoner(ontology(value(l("01", "integer"))));
    assertTrue(assertionOnly.isEntailed(value(l("1.0", "decimal"))));
    assertFalse(assertionOnly.isEntailed(value(l("2.0", "decimal"))));
    assertEquals(Collections.singleton(l("01", "integer")), assertionOnly.getDataPropertyValues(a, p));
  }
  @Test public void maximumOneCountsDistinctValues() throws Exception {
    OWLAxiom max = df.getOWLClassAssertionAxiom(df.getOWLDataMaxCardinality(1, p), a);
    assertTrue(reasoner(ontology(max, value(l("01", "integer")), value(l("1.0", "decimal")))).isConsistent());
    assertFalse(reasoner(ontology(max, value(l("01", "integer")), value(l("2.0", "decimal")))).isConsistent());
  }
  @Test public void qualifiedMaximumZeroRetainsItsFiller() throws Exception {
    OWLAxiom max = df.getOWLClassAssertionAxiom(df.getOWLDataMaxCardinality(0, p, type("integer")), a);
    assertTrue(reasoner(ontology(max, value(l("1.5", "decimal")))).isConsistent());
    assertFalse(reasoner(ontology(max, value(l("1.0", "decimal")))).isConsistent());
  }
  @Test public void qualifiedMaximumOneCountsOnlyMembers() throws Exception {
    OWLAxiom max = df.getOWLClassAssertionAxiom(df.getOWLDataMaxCardinality(1, p, type("integer")), a);
    assertTrue(reasoner(ontology(max, value(l("1.0", "decimal")), value(l("2.5", "decimal")))).isConsistent());
    assertFalse(reasoner(ontology(max, value(l("1.0", "decimal")), value(l("2.0", "decimal")))).isConsistent());
  }
  @Test public void someValuesUsesValueMembershipIncludingIntersections() throws Exception {
    OWLClass c = df.getOWLClass(IRI.create("urn:dt#Positive"));
    OWLAxiom restriction = df.getOWLSubClassOfAxiom(df.getOWLDataSomeValuesFrom(p,
      df.getOWLDataIntersectionOf(type("integer"), type("positiveInteger"))), c);
    assertTrue(reasoner(ontology(restriction, value(l("1.0", "decimal")))).getTypes(a, false).containsEntity(c));
    assertFalse(reasoner(ontology(restriction, value(l("-1.0", "decimal")))).getTypes(a, false).containsEntity(c));
  }
  @Test public void xmlCanonicalValuesConflictWithNegativeAssertions() throws Exception {
    OWLLiteral left = xml("<p b='2' a='1'/>");
    OWLLiteral equal = xml("<p a=\"1\" b=\"2\"></p>");
    assertFalse(reasoner(ontology(value(left), df.getOWLNegativeDataPropertyAssertionAxiom(p, a, equal))).isConsistent());
    assertTrue(reasoner(ontology(value(left), df.getOWLNegativeDataPropertyAssertionAxiom(p, a, xml("<p a='1' b='3'/>")))).isConsistent());
  }

  @Test public void functionalValuesRespectDatatypeFamilies() throws Exception {
    OWLLiteral[][] equal = {{l("true", "boolean"), l("1", "boolean")}, {l("ff", "hexBinary"), l("FF", "hexBinary")},
      {l(" Y Q == ", "base64Binary"), l("YQ==", "base64Binary")}, {l(" a\t b ", "token"), l("a b", "string")},
      {df.getOWLLiteral("chat", "EN"), df.getOWLLiteral("chat", "en")},
      {l("2026-01-01T10:00:00+02:00", "dateTime"), l("2026-01-01T08:00:00Z", "dateTimeStamp")},
      {xml("<p a='1'/>"), xml("<p a=\"1\"></p>")}};
    for (OWLLiteral[] pair : equal)
      assertTrue(Arrays.toString(pair), reasoner(ontology(df.getOWLFunctionalDataPropertyAxiom(p), value(pair[0]), value(pair[1]))).isConsistent());
    OWLLiteral[][] different = {{l("true", "boolean"), l("false", "boolean")}, {l("1", "float"), l("1", "double")},
      {l("+0", "float"), l("-0", "float")}, {l("ff", "hexBinary"), l("/w==", "base64Binary")},
      {df.getOWLLiteral("chat", "en"), df.getOWLLiteral("chat", "fr")}, {l("text", "string"), xml("text")},
      {xml("<p/>"), xml("<p><!--c--></p>")}};
    for (OWLLiteral[] pair : different)
      assertFalse(Arrays.toString(pair), reasoner(ontology(df.getOWLFunctionalDataPropertyAxiom(p), value(pair[0]), value(pair[1]))).isConsistent());
  }

  @Test public void xmlKeyUsesCanonicalValuesWithoutEquatingDifferentContent() throws Exception {
    OWLClass c = df.getOWLClass(IRI.create("urn:dt#C"));
    OWLNamedIndividual b = df.getOWLNamedIndividual(IRI.create("urn:dt#b"));
    OWLNamedIndividual other = df.getOWLNamedIndividual(IRI.create("urn:dt#other"));
    OWLReasoner r = reasoner(ontology(df.getOWLHasKeyAxiom(c, p), df.getOWLClassAssertionAxiom(c, a),
      df.getOWLClassAssertionAxiom(c, b), df.getOWLClassAssertionAxiom(c, other), value(xml("<p a='1'/>")),
      df.getOWLDataPropertyAssertionAxiom(p, b, xml("<p a=\"1\"></p>")),
      df.getOWLDataPropertyAssertionAxiom(p, other, xml("<p a='2'/>"))));
    assertEquals(2, r.getSameIndividuals(a).getSize());
    assertTrue(r.getSameIndividuals(a).contains(b));
    assertFalse(r.getSameIndividuals(a).contains(other));
  }

  @Test public void unknownValuesDoNotProveEqualityOrInequality() throws Exception {
    OWLDatatype custom = df.getOWLDatatype(IRI.create("urn:dt#custom"));
    OWLLiteral first = df.getOWLLiteral("a", custom), second = df.getOWLLiteral("b", custom);
    OWLReasoner r = reasoner(ontology(df.getOWLFunctionalDataPropertyAxiom(p), value(first), value(second)));
    assertTrue("no proved conflict for uninterpreted values", r.isConsistent());
    assertFalse(r.isEntailed(value(df.getOWLLiteral("c", custom))));
    assertTrue(reasoner(ontology(value(first), df.getOWLNegativeDataPropertyAssertionAxiom(p, a, second))).isConsistent());
    assertFalse(reasoner(ontology(value(first), df.getOWLNegativeDataPropertyAssertionAxiom(p, a, first))).isConsistent());
    assertTrue(reasoner(ontology(df.getOWLFunctionalDataPropertyAxiom(p), value(l("2026-01-01T12:00:00", "dateTime")),
      value(l("2026-01-01T12:00:00Z", "dateTime")))).isConsistent());
  }

  @Test public void unsupportedCustomDefinitionsAndFacetRangesRemainUndecided() throws Exception {
    OWLDatatype custom = df.getOWLDatatype(IRI.create("urn:dt#custom"));
    OWLClass c = df.getOWLClass(IRI.create("urn:dt#C"));
    OWLDatatypeRestriction positive = df.getOWLDatatypeRestriction(type("integer"), OWLFacet.MIN_INCLUSIVE, l("5", "integer"));
    OWLDataRange[] ranges = {custom, positive, df.getOWLDataUnionOf(type("integer"), type("boolean")),
      df.getOWLDataComplementOf(type("string")), df.getOWLDataOneOf(l("5", "integer"))};
    for (OWLDataRange range : ranges) {
      OWLReasoner r = reasoner(ontology(df.getOWLDatatypeDefinitionAxiom(custom, type("integer")),
        df.getOWLDataPropertyRangeAxiom(p, range), value(l("outside", "string"))));
      assertTrue("unsupported constraints are not checked: " + range, r.isConsistent());
      OWLReasoner membership = reasoner(ontology(df.getOWLDatatypeDefinitionAxiom(custom, type("integer")),
        df.getOWLSubClassOfAxiom(df.getOWLDataSomeValuesFrom(p, range), c), value(l("6", "integer"))));
      assertFalse("unsupported membership must not be invented: " + range, membership.getTypes(a, false).containsEntity(c));
    }
  }

  @Test public void qualifiedIntersectionCountsValuesOnlyInEveryOperand() throws Exception {
    OWLDataRange range = df.getOWLDataIntersectionOf(type("integer"), type("positiveInteger"));
    OWLAxiom max = df.getOWLClassAssertionAxiom(df.getOWLDataMaxCardinality(1, p, range), a);
    assertTrue(reasoner(ontology(max, value(l("1.0", "decimal")), value(l("-2", "integer")))).isConsistent());
    assertFalse(reasoner(ontology(max, value(l("1.0", "decimal")), value(l("2", "integer")))).isConsistent());
  }

  @Test public void importsEqualityAndRetractionsAffectDatatypeConflicts() throws Exception {
    OWLOntology imported = manager.createOntology(IRI.create("urn:dt#imported"));
    manager.addAxiom(imported, df.getOWLFunctionalDataPropertyAxiom(p));
    OWLNamedIndividual b = df.getOWLNamedIndividual(IRI.create("urn:dt#b"));
    OWLOntology o = ontology(value(l("1", "int")), df.getOWLDataPropertyAssertionAxiom(p, b, l("2.0", "decimal")));
    OWLImportsDeclaration declaration = df.getOWLImportsDeclaration(IRI.create("urn:dt#imported"));
    manager.applyChange(new AddImport(o, declaration));
    OWLReasoner r = reasoner(o); assertTrue(r.isConsistent());
    OWLAxiom same = df.getOWLSameIndividualAxiom(a, b); manager.addAxiom(o, same);
    assertFalse(r.isConsistent());
    manager.removeAxiom(o, same); assertTrue(r.isConsistent());
    manager.addAxiom(o, same); assertFalse(r.isConsistent());
    manager.removeAxiom(imported, df.getOWLFunctionalDataPropertyAxiom(p)); assertTrue(r.isConsistent());
  }

  @Test public void hasValueRuleSelectionIsHonoredByPublicEngine() throws Exception {
    OWLClass c = df.getOWLClass(IRI.create("urn:dt#C"));
    OWLOntology o = ontology(df.getOWLSubClassOfAxiom(df.getOWLDataHasValue(p, l("1.0", "decimal")), c), value(l("01", "integer")));
    SWRLRuleEngine engine = SWRLAPIFactory.createSWRLRuleEngine(o);
    engine.getOWL2RLEngine().disableRules(OWL2RLRule.CLS_HV2); engine.infer();
    assertFalse(o.containsAxiom(df.getOWLClassAssertionAxiom(c, a)));
    engine.getOWL2RLEngine().enableRules(OWL2RLRule.CLS_HV2); engine.infer();
    assertTrue(o.containsAxiom(df.getOWLClassAssertionAxiom(c, a)));
  }

  @Test public void serializedLiteralsRetainLexicalFormsDatatypesAndLanguages() throws Exception {
    Set<OWLLiteral> literals = new HashSet<>(Arrays.asList(xml("<p b='2' a='1'/>"), l("01", "integer"),
      l("12345678901234567890.123456789", "decimal"), df.getOWLLiteral("chat", "fr"), l("", "string")));
    OWLOntology o = ontology(); for (OWLLiteral literal : literals) manager.addAxiom(o, value(literal));
    org.semanticweb.owlapi.io.StringDocumentTarget target = new org.semanticweb.owlapi.io.StringDocumentTarget();
    manager.saveOntology(o, new org.semanticweb.owlapi.formats.FunctionalSyntaxDocumentFormat(), target);
    OWLOntology loaded = OWLManager.createOWLOntologyManager().loadOntologyFromOntologyDocument(
      new org.semanticweb.owlapi.io.StringDocumentSource(target.toString()));
    OWLReasoner r = reasoner(loaded);
    assertEquals(literals, r.getDataPropertyValues(a, p));
    assertTrue(r.isEntailed(value(xml("<p a=\"1\" b=\"2\"></p>"))));
    assertFalse(r.isEntailed(value(xml("<p a='2' b='2'/>"))));
  }
}
