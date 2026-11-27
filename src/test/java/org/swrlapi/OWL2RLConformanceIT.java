package org.swrlapi;

import org.junit.After;
import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.reasoner.BufferingMode;
import org.semanticweb.owlapi.reasoner.FreshEntitiesException;
import org.semanticweb.owlapi.reasoner.FreshEntityPolicy;
import org.semanticweb.owlapi.reasoner.IndividualNodeSetPolicy;
import org.semanticweb.owlapi.reasoner.NullReasonerProgressMonitor;
import org.semanticweb.owlapi.reasoner.SimpleConfiguration;
import org.swrlapi.core.SWRLRuleEngine;
import org.swrlapi.drools.reasoner.DroolsOWLReasoner;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.owl2rl.OWL2RLNames.OWL2RLRule;
import org.swrlapi.sqwrl.SQWRLQueryEngine;
import org.swrlapi.sqwrl.SQWRLResult;

import java.util.*;

import static org.junit.Assert.*;

/** Public API regressions for the bounded OWL 2 RL support matrix. */
public class OWL2RLConformanceIT
{
  private final OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
  private final OWLDataFactory df = manager.getOWLDataFactory();
  private final List<OWLReasoner> reasoners = new ArrayList<>();

  private OWLClass c(String name) { return df.getOWLClass(IRI.create("urn:conformance#" + name)); }
  private OWLNamedIndividual i(String name) { return df.getOWLNamedIndividual(IRI.create("urn:conformance#" + name)); }
  private OWLObjectProperty p(String name) { return df.getOWLObjectProperty(IRI.create("urn:conformance#" + name)); }
  private OWLDataProperty d(String name) { return df.getOWLDataProperty(IRI.create("urn:conformance#" + name)); }
  private OWLOntology ontology(OWLAxiom... axioms) throws Exception { return manager.createOntology(new HashSet<>(Arrays.asList(axioms))); }
  private OWLReasoner reasoner(OWLOntology ontology) {
    OWLReasoner reasoner = SWRLAPIFactory.createSWRLRuleEngine(ontology).getOWLReasoner();
    reasoners.add(reasoner);
    return reasoner;
  }
  @After public void dispose() { reasoners.forEach(OWLReasoner::dispose); }

  @Test public void objectUniversalRestrictionsReverseTheSubpropertyDirection() throws Exception {
    OWLReasoner r = reasoner(ontology(
      df.getOWLSubObjectPropertyOfAxiom(p("p"), p("q")),
      df.getOWLEquivalentClassesAxiom(c("OnlyP"), df.getOWLObjectAllValuesFrom(p("p"), c("A"))),
      df.getOWLEquivalentClassesAxiom(c("OnlyQ"), df.getOWLObjectAllValuesFrom(p("q"), c("A")))));
    assertTrue(r.getSuperClasses(c("OnlyQ"), false).containsEntity(c("OnlyP")));
    assertFalse(r.getSuperClasses(c("OnlyP"), false).containsEntity(c("OnlyQ")));
  }

  @Test public void objectUniversalRestrictionDoesNotConstrainExtraSuperpropertyEdges() throws Exception {
    OWLReasoner r = reasoner(ontology(
      df.getOWLSubObjectPropertyOfAxiom(p("p"), p("q")),
      df.getOWLEquivalentClassesAxiom(c("OnlyP"), df.getOWLObjectAllValuesFrom(p("p"), c("A"))),
      df.getOWLEquivalentClassesAxiom(c("OnlyQ"), df.getOWLObjectAllValuesFrom(p("q"), c("A"))),
      df.getOWLClassAssertionAxiom(c("OnlyP"), i("a")),
      df.getOWLObjectPropertyAssertionAxiom(p("q"), i("a"), i("b")),
      df.getOWLClassAssertionAxiom(df.getOWLObjectComplementOf(c("A")), i("b"))));
    assertTrue("a p-only restriction says nothing about additional q edges", r.isConsistent());
    assertFalse(r.getTypes(i("a"), false).containsEntity(c("OnlyQ")));
    assertFalse(r.getTypes(i("b"), false).containsEntity(c("A")));
  }

  @Test public void dataUniversalRestrictionsReverseTheSubpropertyDirection() throws Exception {
    OWLReasoner r = reasoner(ontology(
      df.getOWLSubDataPropertyOfAxiom(d("p"), d("q")),
      df.getOWLEquivalentClassesAxiom(c("OnlyP"), df.getOWLDataAllValuesFrom(d("p"), df.getIntegerOWLDatatype())),
      df.getOWLEquivalentClassesAxiom(c("OnlyQ"), df.getOWLDataAllValuesFrom(d("q"), df.getIntegerOWLDatatype()))));
    assertTrue(r.getSuperClasses(c("OnlyQ"), false).containsEntity(c("OnlyP")));
    assertFalse(r.getSuperClasses(c("OnlyP"), false).containsEntity(c("OnlyQ")));
  }

  @Test public void dataUniversalRestrictionDoesNotConstrainExtraSuperpropertyValues() throws Exception {
    OWLReasoner r = reasoner(ontology(
      df.getOWLSubDataPropertyOfAxiom(d("p"), d("q")),
      df.getOWLEquivalentClassesAxiom(c("OnlyP"), df.getOWLDataAllValuesFrom(d("p"), df.getIntegerOWLDatatype())),
      df.getOWLEquivalentClassesAxiom(c("OnlyQ"), df.getOWLDataAllValuesFrom(d("q"), df.getIntegerOWLDatatype())),
      df.getOWLClassAssertionAxiom(c("OnlyP"), i("a")),
      df.getOWLDataPropertyAssertionAxiom(d("q"), i("a"), "text")));
    assertTrue(r.isConsistent());
    assertFalse(r.getTypes(i("a"), false).containsEntity(c("OnlyQ")));
  }

  @Test public void equivalentClassesEntailmentCombinesPairwiseConsequences() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLEquivalentClassesAxiom(c("A"), c("B")),
      df.getOWLEquivalentClassesAxiom(c("B"), c("C"))));
    assertTrue(r.isEntailed(df.getOWLEquivalentClassesAxiom(c("A"), c("B"), c("C"))));
    assertFalse(r.isEntailed(df.getOWLEquivalentClassesAxiom(c("A"), c("B"), c("Other"))));
  }

  @Test public void equivalentObjectPropertiesEntailmentCombinesPairwiseConsequences() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLEquivalentObjectPropertiesAxiom(p("p"), p("q")),
      df.getOWLEquivalentObjectPropertiesAxiom(p("q"), p("r"))));
    assertTrue(r.isEntailed(df.getOWLEquivalentObjectPropertiesAxiom(p("p"), p("q"), p("r"))));
    assertFalse(r.isEntailed(df.getOWLEquivalentObjectPropertiesAxiom(p("p"), p("q"), p("other"))));
  }

  @Test public void equivalentDataPropertiesEntailmentCombinesPairwiseConsequences() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLEquivalentDataPropertiesAxiom(d("p"), d("q")),
      df.getOWLEquivalentDataPropertiesAxiom(d("q"), d("r"))));
    assertTrue(r.isEntailed(df.getOWLEquivalentDataPropertiesAxiom(d("p"), d("q"), d("r"))));
    assertFalse(r.isEntailed(df.getOWLEquivalentDataPropertiesAxiom(d("p"), d("q"), d("other"))));
  }

  @Test public void sameIndividualsEntailmentCombinesPairwiseConsequences() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLSameIndividualAxiom(i("a"), i("b")),
      df.getOWLSameIndividualAxiom(i("b"), i("c"))));
    assertTrue(r.isEntailed(df.getOWLSameIndividualAxiom(i("a"), i("b"), i("c"))));
    assertFalse(r.isEntailed(df.getOWLSameIndividualAxiom(i("a"), i("b"), i("other"))));
  }

  @Test public void differentIndividualsEntailmentRequiresEveryPair() throws Exception {
    OWLOntology o = ontology(df.getOWLDifferentIndividualsAxiom(i("a"), i("b")),
      df.getOWLDifferentIndividualsAxiom(i("a"), i("c")));
    OWLReasoner r = reasoner(o);
    OWLAxiom allDifferent = df.getOWLDifferentIndividualsAxiom(i("a"), i("b"), i("c"));
    assertFalse(r.isEntailed(allDifferent));
    manager.addAxiom(o, df.getOWLDifferentIndividualsAxiom(i("b"), i("c")));
    assertTrue(r.isEntailed(allDifferent));
  }

  @Test public void disjointClassesEntailmentRequiresEveryPair() throws Exception {
    OWLOntology o = ontology(df.getOWLDisjointClassesAxiom(c("A"), c("B")),
      df.getOWLDisjointClassesAxiom(c("A"), c("C")));
    OWLReasoner r = reasoner(o);
    OWLAxiom disjoint = df.getOWLDisjointClassesAxiom(c("A"), c("B"), c("C"));
    assertFalse(r.isEntailed(disjoint));
    manager.addAxiom(o, df.getOWLDisjointClassesAxiom(c("B"), c("C")));
    assertTrue(r.isEntailed(disjoint));
  }

  @Test public void entailmentPreparesNewAnonymousQueryExpressionsWithoutAssertingThem() throws Exception {
    OWLOntology o = ontology(df.getOWLClassAssertionAxiom(c("A"), i("a")),
      df.getOWLClassAssertionAxiom(c("B"), i("a")));
    Set<OWLAxiom> before = o.getAxioms();
    OWLReasoner r = reasoner(o);
    OWLClassExpression intersection = df.getOWLObjectIntersectionOf(c("A"), c("B"));
    assertTrue(r.isEntailed(df.getOWLClassAssertionAxiom(intersection, i("a"))));
    assertTrue(r.isEntailed(df.getOWLSubClassOfAxiom(intersection, c("A"))));
    assertFalse(r.isEntailed(df.getOWLClassAssertionAxiom(df.getOWLObjectIntersectionOf(c("A"), c("Other")), i("a"))));
    assertEquals(before, o.getAxioms());
  }

  @Test public void equalityConnectsImportedChainsAndKeysAndRetractionSplitsThem() throws Exception {
    OWLOntology imported = manager.createOntology(IRI.create("urn:conformance:imported"));
    manager.addAxioms(imported, new HashSet<>(Arrays.asList(
      df.getOWLSubPropertyChainOfAxiom(Arrays.asList(p("p"), p("q")), p("key")),
      df.getOWLHasKeyAxiom(c("Person"), p("key")),
      df.getOWLObjectPropertyAssertionAxiom(p("p"), i("a"), i("left")),
      df.getOWLObjectPropertyAssertionAxiom(p("q"), i("right"), i("value")),
      df.getOWLObjectPropertyAssertionAxiom(p("key"), i("b"), i("value")))));
    OWLOntology o = ontology(df.getOWLClassAssertionAxiom(c("Person"), i("a")),
      df.getOWLClassAssertionAxiom(c("Person"), i("b")));
    manager.applyChange(new AddImport(o, df.getOWLImportsDeclaration(IRI.create("urn:conformance:imported"))));
    OWLAxiom equality = df.getOWLSameIndividualAxiom(i("left"), i("right"));
    OWLReasoner r = reasoner(o);
    assertTrue(r.getObjectPropertyValues(i("a"), p("key")).isEmpty());
    assertFalse(r.getSameIndividuals(i("a")).contains(i("b")));
    manager.addAxiom(imported, equality);
    assertEquals(Collections.singleton(i("value")), r.getObjectPropertyValues(i("a"), p("key")).getFlattened());
    assertEquals(new HashSet<>(Arrays.asList(i("a"), i("b"))), r.getSameIndividuals(i("a")).getEntities());
    assertFalse(r.getObjectPropertyValues(i("value"), p("key")).containsEntity(i("a")));
    manager.removeAxiom(imported, equality);
    assertTrue(r.getObjectPropertyValues(i("a"), p("key")).isEmpty());
    assertEquals(Collections.singleton(i("a")), r.getSameIndividuals(i("a")).getEntities());
    assertFalse(o.containsAxiom(df.getOWLSameIndividualAxiom(i("a"), i("b"))));
    manager.addAxiom(imported, equality);
    assertTrue(r.getSameIndividuals(i("a")).contains(i("b")));
    manager.applyChange(new RemoveImport(o, df.getOWLImportsDeclaration(IRI.create("urn:conformance:imported"))));
    assertFalse(r.getSameIndividuals(i("a")).contains(i("b")));
    assertTrue(r.getObjectPropertyValues(i("a"), p("key")).isEmpty());
  }

  @Test public void differentIndividualsPropagateAcrossAliasesAndRetract() throws Exception {
    OWLAxiom same = df.getOWLSameIndividualAxiom(i("a"), i("alias"));
    OWLOntology o = ontology(same, df.getOWLDifferentIndividualsAxiom(i("a"), i("b")));
    OWLReasoner r = reasoner(o);
    assertEquals(Collections.singleton(i("b")), r.getDifferentIndividuals(i("alias")).getFlattened());
    assertTrue(r.isEntailed(df.getOWLDifferentIndividualsAxiom(i("alias"), i("b"))));
    assertTrue(r.getDifferentIndividuals(i("b")).containsEntity(i("alias")));
    assertFalse(r.getDifferentIndividuals(i("a")).containsEntity(i("alias")));
    manager.removeAxiom(o, same);
    assertTrue(r.getDifferentIndividuals(i("alias")).isEmpty());
    assertFalse(r.isEntailed(df.getOWLDifferentIndividualsAxiom(i("alias"), i("b"))));
  }

  @Test public void schemaSelectionAndExportAgreeWithQueryResults() throws Exception {
    OWLOntology o = ontology(
      df.getOWLSubObjectPropertyOfAxiom(p("p"), p("q")),
      df.getOWLEquivalentClassesAxiom(c("OnlyP"), df.getOWLObjectAllValuesFrom(p("p"), c("A"))),
      df.getOWLEquivalentClassesAxiom(c("OnlyQ"), df.getOWLObjectAllValuesFrom(p("q"), c("A"))),
      df.getOWLClassAssertionAxiom(c("OnlyQ"), i("a")));
    SWRLRuleEngine engine = SWRLAPIFactory.createSWRLRuleEngine(o);
    OWLAxiom expected = df.getOWLClassAssertionAxiom(c("OnlyP"), i("a"));
    engine.getOWL2RLEngine().disableRules(OWL2RLRule.SCM_AVF2);
    engine.infer();
    assertFalse(o.containsAxiom(expected));
    engine.getOWL2RLEngine().enableRules(OWL2RLRule.SCM_AVF2);
    engine.infer();
    assertTrue(o.containsAxiom(expected));
    SQWRLQueryEngine query = SWRLAPIFactory.createSQWRLQueryEngine(o,
      SWRLAPIFactory.createIRIResolver("urn:conformance#"));
    SQWRLResult result = query.runSQWRLQuery("onlyP", "OnlyP(?x) -> sqwrl:select(?x)");
    assertTrue(result.next());
    assertEquals(i("a").getIRI(), result.getNamedIndividual(0).getIRI());
    assertFalse(result.next());
  }

  @Test public void inverseObjectAssertionEntailmentAgreesWithValueQueries() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLObjectPropertyAssertionAxiom(p("p"), i("a"), i("b"))));
    assertEquals(Collections.singleton(i("a")), r.getObjectPropertyValues(i("b"), p("p").getInverseProperty()).getFlattened());
    assertTrue(r.isEntailed(df.getOWLObjectPropertyAssertionAxiom(p("p").getInverseProperty(), i("b"), i("a"))));
    assertFalse(r.isEntailed(df.getOWLObjectPropertyAssertionAxiom(p("p").getInverseProperty(), i("a"), i("b"))));
  }

  @Test public void keyEqualityConflictsWithAllDifferentAndRecoversAfterRemovingAValue() throws Exception {
    OWLAxiom secondValue = df.getOWLDataPropertyAssertionAxiom(d("id"), i("b"), 1);
    OWLOntology o = ontology(df.getOWLHasKeyAxiom(c("Person"), d("id")),
      df.getOWLClassAssertionAxiom(c("Person"), i("a")), df.getOWLClassAssertionAxiom(c("Person"), i("b")),
      df.getOWLDataPropertyAssertionAxiom(d("id"), i("a"), 1), secondValue,
      df.getOWLDifferentIndividualsAxiom(i("a"), i("unrelated"), i("b")));
    OWLReasoner r = reasoner(o);
    assertFalse(r.isConsistent());
    manager.removeAxiom(o, secondValue);
    assertTrue(r.isConsistent());
    assertFalse(r.getSameIndividuals(i("a")).contains(i("b")));
  }

  @Test public void naryDisjointPropertiesUseEveryPairAndRequireBothAssertions() throws Exception {
    OWLAxiom objectEdge = df.getOWLObjectPropertyAssertionAxiom(p("r"), i("a"), i("b"));
    OWLOntology objectOntology = ontology(df.getOWLDisjointObjectPropertiesAxiom(p("p"), p("q"), p("r")),
      df.getOWLObjectPropertyAssertionAxiom(p("p"), i("a"), i("b")), objectEdge);
    OWLReasoner objects = reasoner(objectOntology);
    assertFalse(objects.isConsistent());
    manager.removeAxiom(objectOntology, objectEdge);
    assertTrue(objects.isConsistent());
    OWLAxiom dataEdge = df.getOWLDataPropertyAssertionAxiom(d("r"), i("a"), 1);
    OWLOntology dataOntology = ontology(df.getOWLDisjointDataPropertiesAxiom(d("p"), d("q"), d("r")),
      df.getOWLDataPropertyAssertionAxiom(d("p"), i("a"), 1), dataEdge);
    OWLReasoner data = reasoner(dataOntology);
    assertFalse(data.isConsistent());
    manager.removeAxiom(dataOntology, dataEdge);
    assertTrue(data.isConsistent());
  }

  @Test public void sameIndividualsDoNotEquatePunnedProperties() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLSameIndividualAxiom(i("p"), i("q")),
      df.getOWLObjectPropertyAssertionAxiom(p("p"), i("a"), i("b")),
      df.getOWLDeclarationAxiom(p("q"))));
    assertTrue(r.getSameIndividuals(i("p")).contains(i("q")));
    assertTrue(r.getObjectPropertyValues(i("a"), p("q")).isEmpty());
    assertFalse(r.getEquivalentObjectProperties(p("p")).contains(p("q")));
  }

  @Test public void advertisedEntailmentTypesHavePositiveAndNegativePublicCases() throws Exception {
    Object[][] cases = {
      {new OWLAxiom[]{df.getOWLSubClassOfAxiom(c("A"), c("B")), df.getOWLSubClassOfAxiom(c("B"), c("C"))},
        df.getOWLSubClassOfAxiom(c("A"), c("C")), df.getOWLSubClassOfAxiom(c("C"), c("A"))},
      {new OWLAxiom[]{df.getOWLSubClassOfAxiom(c("A"), c("B")), df.getOWLClassAssertionAxiom(c("A"), i("a"))},
        df.getOWLClassAssertionAxiom(c("B"), i("a")), df.getOWLClassAssertionAxiom(c("B"), i("other"))},
      {new OWLAxiom[]{df.getOWLSubObjectPropertyOfAxiom(p("p"), p("q")), df.getOWLObjectPropertyAssertionAxiom(p("p"), i("a"), i("b"))},
        df.getOWLObjectPropertyAssertionAxiom(p("q"), i("a"), i("b")), df.getOWLObjectPropertyAssertionAxiom(p("q"), i("b"), i("a"))},
      {new OWLAxiom[]{df.getOWLSubDataPropertyOfAxiom(d("p"), d("q")), df.getOWLDataPropertyAssertionAxiom(d("p"), i("a"), 1)},
        df.getOWLDataPropertyAssertionAxiom(d("q"), i("a"), 1), df.getOWLDataPropertyAssertionAxiom(d("q"), i("a"), 2)},
      {new OWLAxiom[]{df.getOWLSameIndividualAxiom(i("a"), i("b")), df.getOWLSameIndividualAxiom(i("b"), i("c"))},
        df.getOWLSameIndividualAxiom(i("a"), i("c")), df.getOWLSameIndividualAxiom(i("a"), i("other"))},
      {new OWLAxiom[]{df.getOWLDifferentIndividualsAxiom(i("a"), i("b")), df.getOWLSameIndividualAxiom(i("b"), i("c"))},
        df.getOWLDifferentIndividualsAxiom(i("a"), i("c")), df.getOWLDifferentIndividualsAxiom(i("a"), i("other"))},
      {new OWLAxiom[]{df.getOWLEquivalentClassesAxiom(c("A"), c("B")), df.getOWLEquivalentClassesAxiom(c("B"), c("C"))},
        df.getOWLEquivalentClassesAxiom(c("A"), c("C")), df.getOWLEquivalentClassesAxiom(c("A"), c("Other"))},
      {new OWLAxiom[]{df.getOWLDisjointClassesAxiom(c("A"), c("B"), c("C"))},
        df.getOWLDisjointClassesAxiom(c("B"), c("C")), df.getOWLDisjointClassesAxiom(c("B"), c("Other"))},
      {new OWLAxiom[]{df.getOWLSubObjectPropertyOfAxiom(p("p"), p("q")), df.getOWLSubObjectPropertyOfAxiom(p("q"), p("r"))},
        df.getOWLSubObjectPropertyOfAxiom(p("p"), p("r")), df.getOWLSubObjectPropertyOfAxiom(p("r"), p("p"))},
      {new OWLAxiom[]{df.getOWLSubDataPropertyOfAxiom(d("p"), d("q")), df.getOWLSubDataPropertyOfAxiom(d("q"), d("r"))},
        df.getOWLSubDataPropertyOfAxiom(d("p"), d("r")), df.getOWLSubDataPropertyOfAxiom(d("r"), d("p"))},
      {new OWLAxiom[]{df.getOWLEquivalentObjectPropertiesAxiom(p("p"), p("q")), df.getOWLEquivalentObjectPropertiesAxiom(p("q"), p("r"))},
        df.getOWLEquivalentObjectPropertiesAxiom(p("p"), p("r")), df.getOWLEquivalentObjectPropertiesAxiom(p("p"), p("other"))},
      {new OWLAxiom[]{df.getOWLEquivalentDataPropertiesAxiom(d("p"), d("q")), df.getOWLEquivalentDataPropertiesAxiom(d("q"), d("r"))},
        df.getOWLEquivalentDataPropertiesAxiom(d("p"), d("r")), df.getOWLEquivalentDataPropertiesAxiom(d("p"), d("other"))},
      {new OWLAxiom[]{df.getOWLObjectPropertyDomainAxiom(p("p"), c("A")), df.getOWLSubClassOfAxiom(c("A"), c("B"))},
        df.getOWLObjectPropertyDomainAxiom(p("p"), c("B")), df.getOWLObjectPropertyDomainAxiom(p("p"), c("Other"))},
      {new OWLAxiom[]{df.getOWLObjectPropertyRangeAxiom(p("p"), c("A")), df.getOWLSubClassOfAxiom(c("A"), c("B"))},
        df.getOWLObjectPropertyRangeAxiom(p("p"), c("B")), df.getOWLObjectPropertyRangeAxiom(p("p"), c("Other"))},
      {new OWLAxiom[]{df.getOWLDataPropertyDomainAxiom(d("p"), c("A")), df.getOWLSubClassOfAxiom(c("A"), c("B"))},
        df.getOWLDataPropertyDomainAxiom(d("p"), c("B")), df.getOWLDataPropertyDomainAxiom(d("p"), c("Other"))}
    };
    Set<AxiomType<?>> covered = new HashSet<>();
    for (Object[] row : cases) {
      OWLReasoner r = reasoner(ontology((OWLAxiom[])row[0]));
      OWLAxiom positive = (OWLAxiom)row[1], negative = (OWLAxiom)row[2];
      assertTrue(r.isEntailmentCheckingSupported(positive.getAxiomType()));
      assertTrue("required conclusion " + positive, r.isEntailed(positive));
      assertFalse("forbidden conclusion " + negative, r.isEntailed(negative));
      assertTrue(r.isEntailed(Collections.emptySet()));
      assertFalse(r.isEntailed(new HashSet<>(Arrays.asList(positive, negative))));
      covered.add(positive.getAxiomType());
    }
    assertEquals(15, covered.size());
    OWLReasoner r = reasoners.get(0);
    for (AxiomType<?> type : AxiomType.AXIOM_TYPES)
      assertEquals("advertised type must have a public case: " + type, covered.contains(type), r.isEntailmentCheckingSupported(type));
  }

  @Test public void entailmentHonorsFreshEntityPolicyAndIgnoresAnnotations() throws Exception {
    OWLAxiom known = df.getOWLClassAssertionAxiom(c("A"), i("a"));
    OWLReasoner r = new DroolsOWLReasoner(ontology(known), new SimpleConfiguration(
      new NullReasonerProgressMonitor(), FreshEntityPolicy.DISALLOW, Long.MAX_VALUE,
      IndividualNodeSetPolicy.BY_SAME_AS), BufferingMode.NON_BUFFERING);
    reasoners.add(r);
    OWLAnnotation note = df.getOWLAnnotation(df.getOWLAnnotationProperty(IRI.create("urn:conformance:note")),
      df.getOWLLiteral("query annotation"));
    OWLAxiom annotated = known.getAnnotatedAxiom(Collections.singleton(note));
    assertTrue(r.isEntailed(annotated));
    try {
      r.isEntailed(df.getOWLClassAssertionAxiom(c("Fresh"), i("a")));
      fail("fresh query entity must be rejected under DISALLOW");
    } catch (FreshEntitiesException expected) {
      assertTrue(expected.getEntities().contains(c("Fresh")));
    }
  }
}
