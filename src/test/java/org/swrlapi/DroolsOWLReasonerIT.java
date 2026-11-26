package org.swrlapi;

import org.junit.After;
import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.reasoner.*;
import org.swrlapi.core.SWRLRuleEngine;
import org.swrlapi.drools.reasoner.DroolsOWLReasoner;
import org.swrlapi.factory.SWRLAPIFactory;

import java.util.*;
import static org.junit.Assert.*;

public class DroolsOWLReasonerIT
{
  private final OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
  private final OWLDataFactory df = manager.getOWLDataFactory();
  private final List<OWLReasoner> reasoners = new ArrayList<>();
  private OWLClass c(String name) { return df.getOWLClass(IRI.create("urn:reasoner#" + name)); }
  private OWLNamedIndividual i(String name) { return df.getOWLNamedIndividual(IRI.create("urn:reasoner#" + name)); }
  private OWLObjectProperty p(String name) { return df.getOWLObjectProperty(IRI.create("urn:reasoner#" + name)); }
  private OWLDataProperty d(String name) { return df.getOWLDataProperty(IRI.create("urn:reasoner#" + name)); }
  private OWLOntology ontology(OWLAxiom... axioms) throws Exception {
    return manager.createOntology(new HashSet<>(Arrays.asList(axioms)));
  }
  private OWLReasoner reasoner(OWLOntology ontology) {
    OWLReasoner result = SWRLAPIFactory.createSWRLRuleEngine(ontology).getOWLReasoner();
    reasoners.add(result);
    return result;
  }
  @After public void dispose() { reasoners.forEach(OWLReasoner::dispose); }

  @Test public void accessorCachesUsableReasonerAndReplacesDisposedInstance() throws Exception {
    OWLOntology ontology = ontology();
    SWRLRuleEngine engine = SWRLAPIFactory.createSWRLRuleEngine(ontology);
    OWLReasoner r = engine.getOWLReasoner(); reasoners.add(r);
    assertSame(r, engine.getOWLReasoner());
    assertSame(ontology, r.getRootOntology());
    assertFalse(r.isPrecomputed(InferenceType.CLASS_HIERARCHY));
    r.precomputeInferences(InferenceType.CLASS_HIERARCHY);
    assertTrue(r.isPrecomputed(InferenceType.CLASS_HIERARCHY));
    assertTrue(r.isConsistent());
    r.dispose();
    try { r.isConsistent(); fail(); } catch (IllegalStateException expected) { }
    OWLReasoner replacement = engine.getOWLReasoner(); reasoners.add(replacement);
    assertNotSame(r, replacement);
    assertTrue(replacement.isConsistent());
  }

  @Test public void builtInNodesAndSatisfiabilityAreCorrect() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLSubClassOfAxiom(c("Empty"), df.getOWLNothing())));
    assertTrue(r.getTopClassNode().contains(df.getOWLThing()));
    assertFalse(r.getTopClassNode().contains(df.getOWLNothing()));
    assertTrue(r.getBottomClassNode().contains(df.getOWLNothing()));
    assertTrue(r.getUnsatisfiableClasses().contains(c("Empty")));
    assertTrue(r.isSatisfiable(df.getOWLThing()));
    assertFalse(r.isSatisfiable(df.getOWLNothing()));
    assertFalse(r.isSatisfiable(c("Empty")));
    assertTrue(r.isSatisfiable(c("Fresh")));
    assertTrue(r.getTopObjectPropertyNode().contains(df.getOWLTopObjectProperty()));
    assertTrue(r.getBottomObjectPropertyNode().contains(df.getOWLBottomObjectProperty()));
    assertTrue(r.getTopDataPropertyNode().contains(df.getOWLTopDataProperty()));
    assertTrue(r.getBottomDataPropertyNode().contains(df.getOWLBottomDataProperty()));
  }

  @Test public void classHierarchyDistinguishesDirectAndTransitiveRelations() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLSubClassOfAxiom(c("A"), c("B")), df.getOWLSubClassOfAxiom(c("B"), c("C")), df.getOWLEquivalentClassesAxiom(c("B"), c("B2"))));
    assertTrue(r.getSuperClasses(c("A"), false).containsEntity(c("C")));
    assertFalse(r.getSuperClasses(c("A"), true).containsEntity(c("C")));
    assertTrue(r.getSuperClasses(c("A"), true).containsEntity(c("B")));
    assertTrue(r.getSubClasses(c("C"), false).containsEntity(c("A")));
    assertFalse(r.getSubClasses(c("C"), true).containsEntity(c("A")));
    assertTrue(r.getSubClasses(c("C"), true).containsEntity(c("B")));
    assertEquals(new HashSet<>(Arrays.asList(c("B"), c("B2"))), r.getEquivalentClasses(c("B")).getEntities());
  }

  @Test public void typesAndInstancesIncludeInferenceAndRespectDirectFlag() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLSubClassOfAxiom(c("A"), c("B")), df.getOWLClassAssertionAxiom(c("A"), i("x"))));
    assertTrue(r.getTypes(i("x"), false).containsEntity(c("B")));
    assertFalse(r.getTypes(i("x"), true).containsEntity(c("B")));
    assertTrue(r.getTypes(i("x"), true).containsEntity(c("A")));
    assertTrue(r.getInstances(c("B"), false).containsEntity(i("x")));
    assertFalse(r.getInstances(c("B"), true).containsEntity(i("x")));
    assertTrue(r.getInstances(c("A"), true).containsEntity(i("x")));
    assertTrue(r.getInstances(df.getOWLThing(), false).containsEntity(i("x")));
  }

  @Test public void propertyHierarchyAndValuesAreInferred() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLSubObjectPropertyOfAxiom(p("p"), p("q")), df.getOWLSubObjectPropertyOfAxiom(p("q"), p("r")), df.getOWLObjectPropertyAssertionAxiom(p("p"), i("x"), i("y")), df.getOWLSubDataPropertyOfAxiom(d("d"), d("e")), df.getOWLSubDataPropertyOfAxiom(d("e"), d("f")), df.getOWLDataPropertyAssertionAxiom(d("d"), i("x"), df.getOWLLiteral("chat", "fr"))));
    assertTrue(r.getSuperObjectProperties(p("p"), false).containsEntity(p("r")));
    assertFalse(r.getSuperObjectProperties(p("p"), true).containsEntity(p("r")));
    assertTrue(r.getSubObjectProperties(p("r"), true).containsEntity(p("q")));
    assertTrue(r.getObjectPropertyValues(i("x"), p("r")).containsEntity(i("y")));
    assertTrue(r.getSuperDataProperties(d("d"), false).containsEntity(d("f")));
    assertFalse(r.getSuperDataProperties(d("d"), true).containsEntity(d("f")));
    assertTrue(r.getSubDataProperties(d("f"), true).containsEntity(d("e")));
    assertEquals(Collections.singleton(df.getOWLLiteral("chat", "fr")), r.getDataPropertyValues(i("x"), d("f")));
  }

  @Test public void propertyDomainsAndRangesAreDistinctAndHonorDirect() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLObjectPropertyDomainAxiom(p("p"), c("Domain")), df.getOWLObjectPropertyRangeAxiom(p("p"), c("Range")), df.getOWLSubClassOfAxiom(c("Domain"), c("Parent")), df.getOWLDataPropertyDomainAxiom(d("d"), c("Domain"))));
    assertTrue(r.getObjectPropertyDomains(p("p"), true).containsEntity(c("Domain")));
    assertFalse(r.getObjectPropertyDomains(p("p"), true).containsEntity(c("Range")));
    assertFalse(r.getObjectPropertyDomains(p("p"), true).containsEntity(c("Parent")));
    assertTrue(r.getObjectPropertyDomains(p("p"), false).containsEntity(c("Parent")));
    assertTrue(r.getObjectPropertyRanges(p("p"), true).containsEntity(c("Range")));
    assertTrue(r.getDataPropertyDomains(d("d"), true).containsEntity(c("Domain")));
    assertTrue(r.getDataPropertyDomains(d("d"), false).containsEntity(c("Parent")));
  }

  @Test public void sameDifferentAndDisjointQueriesWork() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLSameIndividualAxiom(i("x"), i("y")), df.getOWLDifferentIndividualsAxiom(i("x"), i("z")), df.getOWLDisjointClassesAxiom(c("A"), c("B")), df.getOWLDisjointObjectPropertiesAxiom(p("p"), p("q")), df.getOWLDisjointDataPropertiesAxiom(d("d"), d("e"))));
    assertTrue(r.getSameIndividuals(i("x")).contains(i("x")));
    assertTrue(r.getSameIndividuals(i("x")).contains(i("y")));
    assertTrue(r.getDifferentIndividuals(i("x")).containsEntity(i("z")));
    assertTrue(r.getDisjointClasses(c("B")).containsEntity(c("A")));
    assertTrue(r.getDisjointObjectProperties(p("q")).containsEntity(p("p")));
    assertTrue(r.getDisjointDataProperties(d("e")).containsEntity(d("d")));
  }

  @Test public void inferredEntailmentsAndUnsupportedAxiomsAreDistinguished() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLSubClassOfAxiom(c("A"), c("B")), df.getOWLClassAssertionAxiom(c("A"), i("x"))));
    OWLAxiom conclusion = df.getOWLClassAssertionAxiom(c("B"), i("x"));
    assertTrue(r.isEntailmentCheckingSupported(AxiomType.CLASS_ASSERTION));
    assertTrue(r.isEntailed(conclusion));
    assertTrue(r.isEntailed(Collections.singleton(conclusion)));
    assertFalse(r.isEntailed(df.getOWLClassAssertionAxiom(c("B"), i("other"))));
    assertFalse(r.isEntailmentCheckingSupported(AxiomType.HAS_KEY));
    try { r.isEntailed(df.getOWLHasKeyAxiom(c("A"), p("p"))); fail(); }
    catch (UnsupportedEntailmentTypeException expected) { }
  }

  @Test public void additionsAndRemovalsRetractInferencesWithoutChangingSource() throws Exception {
    OWLAxiom premise = df.getOWLClassAssertionAxiom(c("A"), i("x"));
    OWLOntology ontology = ontology(df.getOWLSubClassOfAxiom(c("A"), c("B")));
    OWLReasoner r = reasoner(ontology);
    assertFalse(r.getInstances(c("B"), false).containsEntity(i("x")));
    manager.addAxiom(ontology, premise);
    assertTrue(r.getInstances(c("B"), false).containsEntity(i("x")));
    assertEquals(2, ontology.getAxiomCount());
    manager.removeAxiom(ontology, premise);
    assertFalse(r.getInstances(c("B"), false).containsEntity(i("x")));
    assertEquals(1, ontology.getAxiomCount());
  }

  @Test public void importsAndImportedChangesAreObserved() throws Exception {
    OWLOntology root = ontology();
    OWLOntology imported = manager.createOntology(IRI.create("urn:reasoner:import"));
    OWLAxiom premise = df.getOWLClassAssertionAxiom(c("A"), i("x"));
    manager.addAxiom(imported, premise);
    manager.applyChange(new AddImport(root, df.getOWLImportsDeclaration(IRI.create("urn:reasoner:import"))));
    OWLReasoner r = reasoner(root);
    assertTrue(r.getInstances(c("A"), false).containsEntity(i("x")));
    manager.removeAxiom(imported, premise);
    assertFalse(r.getInstances(c("A"), false).containsEntity(i("x")));
  }

  @Test public void bufferedReasonerChangesOnlyAfterFlush() throws Exception {
    OWLOntology ontology = ontology(df.getOWLDeclarationAxiom(c("A")));
    OWLReasoner r = new DroolsOWLReasoner(ontology, new SimpleConfiguration(), BufferingMode.BUFFERING);
    reasoners.add(r);
    assertTrue(r.getInstances(c("A"), false).isEmpty());
    manager.addAxiom(ontology, df.getOWLClassAssertionAxiom(c("A"), i("x")));
    assertTrue(r.getInstances(c("A"), false).isEmpty());
    assertEquals(1, r.getPendingAxiomAdditions().size());
    r.flush();
    assertTrue(r.getInstances(c("A"), false).containsEntity(i("x")));
    assertTrue(r.getPendingChanges().isEmpty());
  }

  @Test public void contradictionIsReportedAndRecoversAfterRemoval() throws Exception {
    OWLAxiom contradiction = df.getOWLClassAssertionAxiom(df.getOWLNothing(), i("x"));
    OWLOntology ontology = ontology(contradiction);
    OWLReasoner r = reasoner(ontology);
    assertFalse(r.isConsistent());
    try { r.getInstances(c("A"), false); fail(); } catch (InconsistentOntologyException expected) { }
    manager.removeAxiom(ontology, contradiction);
    assertTrue(r.isConsistent());
  }

  @Test public void interruptAndTimeoutAreHonored() throws Exception {
    OWLReasoner r = reasoner(ontology());
    r.interrupt();
    try { r.isConsistent(); fail(); } catch (ReasonerInterruptedException expected) { }
    assertTrue(r.isConsistent());
    OWLReasoner limited = new DroolsOWLReasoner(ontology(), new SimpleConfiguration(0), BufferingMode.NON_BUFFERING);
    reasoners.add(limited);
    try { limited.isConsistent(); fail(); } catch (TimeOutException expected) { }
  }

  @Test public void anonymousIntersectionAndUnionQueriesUseAllOperands() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLClassAssertionAxiom(c("A"), i("x")), df.getOWLClassAssertionAxiom(c("B"), i("y")), df.getOWLClassAssertionAxiom(c("A"), i("both")), df.getOWLClassAssertionAxiom(c("B"), i("both"))));
    assertEquals(Collections.singleton(i("both")), r.getInstances(df.getOWLObjectIntersectionOf(c("A"), c("B")), false).getFlattened());
    assertEquals(new HashSet<>(Arrays.asList(i("x"), i("y"), i("both"))), r.getInstances(df.getOWLObjectUnionOf(c("A"), c("B")), false).getFlattened());
  }

  @Test public void swrlRulesParticipateWithoutExportingInferences() throws Exception {
    OWLOntology ontology = ontology(df.getOWLDeclarationAxiom(c("A")), df.getOWLDeclarationAxiom(c("B")), df.getOWLClassAssertionAxiom(c("A"), i("x")));
    SWRLRuleEngine engine = SWRLAPIFactory.createSWRLRuleEngine(ontology, SWRLAPIFactory.createIRIResolver("urn:reasoner#"));
    engine.createSWRLRule("r", "A(?v) -> B(?v)");
    OWLReasoner r = engine.getOWLReasoner(); reasoners.add(r);
    int count = ontology.getAxiomCount();
    assertTrue(r.getInstances(c("B"), false).containsEntity(i("x")));
    assertEquals(count, ontology.getAxiomCount());
  }
  @Test public void inversePropertyQueriesReturnNamedInversesAndReverseValues() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLInverseObjectPropertiesAxiom(p("p"), p("q")), df.getOWLObjectPropertyAssertionAxiom(p("p"), i("x"), i("y"))));
    assertTrue(r.getInverseObjectProperties(p("p")).contains(p("q")));
    assertTrue(r.getEquivalentObjectProperties(p("p").getInverseProperty()).contains(p("q")));
    assertTrue(r.getObjectPropertyValues(i("y"), p("p").getInverseProperty()).containsEntity(i("x")));
  }

  @Test public void propertyHierarchyIncludesBuiltinBounds() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLDeclarationAxiom(p("p")), df.getOWLDeclarationAxiom(d("d"))));
    assertTrue(r.getSuperObjectProperties(p("p"), true).containsEntity(df.getOWLTopObjectProperty()));
    assertTrue(r.getSubObjectProperties(p("p"), true).containsEntity(df.getOWLBottomObjectProperty()));
    assertTrue(r.getSuperDataProperties(d("d"), true).containsEntity(df.getOWLTopDataProperty()));
    assertTrue(r.getSubDataProperties(d("d"), true).containsEntity(df.getOWLBottomDataProperty()));
  }

  @Test public void subclassOfDisjointClassesIsUnsatisfiable() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLDisjointClassesAxiom(c("A"), c("B")), df.getOWLSubClassOfAxiom(c("Empty"), c("A")), df.getOWLSubClassOfAxiom(c("Empty"), c("B"))));
    assertTrue(r.isConsistent());
    assertFalse(r.isSatisfiable(c("Empty")));
    assertTrue(r.getUnsatisfiableClasses().contains(c("Empty")));
  }

  @Test public void freshEntityPolicyIsRespected() throws Exception {
    OWLOntology ontology = ontology(df.getOWLDeclarationAxiom(c("A")));
    OWLReasoner r = new DroolsOWLReasoner(ontology,
      new SimpleConfiguration(new NullReasonerProgressMonitor(), FreshEntityPolicy.DISALLOW, Long.MAX_VALUE, IndividualNodeSetPolicy.BY_NAME), BufferingMode.NON_BUFFERING);
    reasoners.add(r);
    try { r.getInstances(c("Fresh"), false); fail(); } catch (FreshEntitiesException expected) { }
    assertTrue(r.getInstances(c("A"), false).isEmpty());
  }

  @Test public void negativeAssertionsAreImportedAndDetectContradictions() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLNegativeObjectPropertyAssertionAxiom(p("p"), i("x"), i("y")), df.getOWLObjectPropertyAssertionAxiom(p("p"), i("x"), i("y"))));
    assertFalse(r.isConsistent());
  }

  @Test public void bottomNodeOmitsAnonymousEquivalentExpressions() throws Exception {
    OWLReasoner r = reasoner(ontology(df.getOWLEquivalentClassesAxiom(df.getOWLNothing(), df.getOWLObjectIntersectionOf(c("A"), c("B")))));
    assertTrue(r.getBottomClassNode().contains(df.getOWLNothing()));
    assertFalse(r.getBottomClassNode().contains(c("A")));
    assertFalse(r.isSatisfiable(df.getOWLObjectIntersectionOf(c("A"), c("B"))));
  }

}
