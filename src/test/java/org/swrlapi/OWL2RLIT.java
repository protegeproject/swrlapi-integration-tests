package org.swrlapi;

import org.junit.Assert;
import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.parser.SWRLParseException;
import org.swrlapi.sqwrl.SQWRLQueryEngine;
import org.swrlapi.sqwrl.SQWRLResult;
import org.swrlapi.sqwrl.exceptions.SQWRLException;
import org.swrlapi.test.IntegrationTestBase;

import static org.semanticweb.owlapi.apibinding.OWLFunctionalSyntaxFactory.Class;
import static org.semanticweb.owlapi.apibinding.OWLFunctionalSyntaxFactory.ClassAssertion;
import static org.semanticweb.owlapi.apibinding.OWLFunctionalSyntaxFactory.DataProperty;
import static org.semanticweb.owlapi.apibinding.OWLFunctionalSyntaxFactory.DataPropertyAssertion;
import static org.semanticweb.owlapi.apibinding.OWLFunctionalSyntaxFactory.DataPropertyDomain;
import static org.semanticweb.owlapi.apibinding.OWLFunctionalSyntaxFactory.Literal;
import static org.semanticweb.owlapi.apibinding.OWLFunctionalSyntaxFactory.NamedIndividual;
import static org.semanticweb.owlapi.apibinding.OWLFunctionalSyntaxFactory.ObjectProperty;
import static org.semanticweb.owlapi.apibinding.OWLFunctionalSyntaxFactory.ObjectPropertyAssertion;
import static org.semanticweb.owlapi.apibinding.OWLFunctionalSyntaxFactory.ObjectPropertyDomain;
import static org.semanticweb.owlapi.apibinding.OWLFunctionalSyntaxFactory.SameIndividual;
import static org.semanticweb.owlapi.apibinding.OWLFunctionalSyntaxFactory.SubClassOf;

/**
 * NOTE: All tests are designed for parallel execution.
 */
public class OWL2RLIT extends IntegrationTestBase
{
  private static final OWLClass C = Class(iri("C"));
  private static final OWLClass C1 = Class(iri("C1"));
  private static final OWLClass C2 = Class(iri("C2"));
  private static final OWLNamedIndividual S = NamedIndividual(iri("s"));
  private static final OWLNamedIndividual O = NamedIndividual(iri("o"));
  private static final OWLNamedIndividual I = NamedIndividual(iri("i"));
  private static final OWLNamedIndividual I1 = NamedIndividual(iri("i1"));
  private static final OWLNamedIndividual I2 = NamedIndividual(iri("i2"));
  private static final OWLNamedIndividual I3 = NamedIndividual(iri("i3"));
  private static final OWLObjectProperty OP = ObjectProperty(iri("op"));
  private static final OWLDataProperty DP = DataProperty(iri("dp"));

  @Test public void TEST_EQU_REF_C() throws SWRLParseException, SQWRLException, OWLOntologyCreationException
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    SQWRLQueryEngine queryEngine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);

    addOWLAxioms(ontology, ClassAssertion(C, I));

    SQWRLResult result = queryEngine.runSQWRLQuery("q1", "sameAs(i, i) -> sqwrl:select(0)");

    Assert.assertTrue(result.next());
  }

  @Test public void TEST_EQU_REF_OP() throws SWRLParseException, SQWRLException, OWLOntologyCreationException
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    SQWRLQueryEngine queryEngine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);

    addOWLAxioms(ontology, ObjectPropertyAssertion(OP, S, O));

    SQWRLResult result = queryEngine.runSQWRLQuery("q1", "sameAs(s, s) ^ sameAs(o, o) -> sqwrl:select(0)");

    Assert.assertTrue(result.next());
  }

  @Test public void TEST_EQU_REF_DP() throws SWRLParseException, SQWRLException, OWLOntologyCreationException
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    SQWRLQueryEngine queryEngine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);

    addOWLAxioms(ontology, DataPropertyAssertion(DP, S, Literal("1", XSD_INT)));

    SQWRLResult result = queryEngine.runSQWRLQuery("q1", "sameAs(s, s) -> sqwrl:select(0)");

    Assert.assertTrue(result.next());
  }

  @Test public void TEST_EQU_SYM() throws SWRLParseException, SQWRLException, OWLOntologyCreationException
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    SQWRLQueryEngine queryEngine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);

    addOWLAxioms(ontology, SameIndividual(I1, I2));

    SQWRLResult result = queryEngine.runSQWRLQuery("q1", "sameAs(i2, i1) -> sqwrl:select(0)");

    Assert.assertTrue(result.next());
  }

  @Test public void TEST_EQU_TRANS() throws SWRLParseException, SQWRLException, OWLOntologyCreationException
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    SQWRLQueryEngine queryEngine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);

    addOWLAxioms(ontology, SameIndividual(I1, I2), SameIndividual(I2, I3));

    SQWRLResult result = queryEngine.runSQWRLQuery("q1", "sameAs(i1, i3) -> sqwrl:select(0)");

    Assert.assertTrue(result.next());
  }

  @Test public void TEST_EQU_REP_S_C() throws SWRLParseException, SQWRLException, OWLOntologyCreationException
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    SQWRLQueryEngine queryEngine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);

    addOWLAxioms(ontology, SameIndividual(I1, I2), ClassAssertion(C, I1));

    SQWRLResult result = queryEngine.runSQWRLQuery("q1", "C(i2) -> sqwrl:select(0)");

    Assert.assertTrue(result.next());
  }

  @Test public void TEST_EQU_REP_S_OP() throws SWRLParseException, SQWRLException, OWLOntologyCreationException
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    SQWRLQueryEngine queryEngine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);

    addOWLAxioms(ontology, SameIndividual(I1, I2), ObjectPropertyAssertion(OP, I1, O));

    SQWRLResult result = queryEngine.runSQWRLQuery("q1", "op(i2, o) -> sqwrl:select(0)");

    Assert.assertTrue(result.next());
  }

  @Test public void TEST_EQU_REP_S_DP() throws SWRLParseException, SQWRLException, OWLOntologyCreationException
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    SQWRLQueryEngine queryEngine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);

    addOWLAxioms(ontology, SameIndividual(I1, I2), DataPropertyAssertion(DP, I1, Literal("3", XSD_INTEGER)));

    SQWRLResult result = queryEngine.runSQWRLQuery("q1", "dp(i2, 3) -> sqwrl:select(0)");

    Assert.assertTrue(result.next());
  }

  @Test public void TEST_EQU_REP_O() throws SWRLParseException, SQWRLException, OWLOntologyCreationException
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    SQWRLQueryEngine queryEngine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);

    addOWLAxioms(ontology, SameIndividual(I1, I2), ObjectPropertyAssertion(OP, S, I2));

    SQWRLResult result = queryEngine.runSQWRLQuery("q1", "op(s, i1) -> sqwrl:select(0)");

    Assert.assertTrue(result.next());
  }

  @Test public void TEST_PRP_DOM_OP() throws SWRLParseException, SQWRLException, OWLOntologyCreationException
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    SQWRLQueryEngine queryEngine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);

    addOWLAxioms(ontology, ObjectPropertyDomain(OP, C), ObjectPropertyAssertion(OP, S, O));

    SQWRLResult result = queryEngine.runSQWRLQuery("q1", "C(s) -> sqwrl:select(0)");

    Assert.assertTrue(result.next());
  }

  @Test public void TEST_PRP_DOM_DP() throws SWRLParseException, SQWRLException, OWLOntologyCreationException
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    SQWRLQueryEngine queryEngine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);

    addOWLAxioms(ontology, DataPropertyDomain(DP, C), DataPropertyAssertion(DP, S, Literal("1", XSD_INTEGER)));

    SQWRLResult result = queryEngine.runSQWRLQuery("q1", "C(s) -> sqwrl:select(0)");

    Assert.assertTrue(result.next());
  }

  @Test public void intersectionMembershipImpliesEachOperand() throws Exception
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    addOWLAxioms(ontology, ClassAssertion(OWLManager.getOWLDataFactory().getOWLObjectIntersectionOf(C1, C2), I));
    SQWRLQueryEngine engine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);
    Assert.assertTrue(engine.runSQWRLQuery("intersection", "C1(i) ^ C2(i) -> sqwrl:select(0)").next());
  }

  @Test public void operandMembershipImpliesUnionSuperClass() throws Exception
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    addOWLAxioms(ontology, SubClassOf(OWLManager.getOWLDataFactory().getOWLObjectUnionOf(C1, C2), C), ClassAssertion(C2, I));
    SQWRLQueryEngine engine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);
    Assert.assertTrue(engine.runSQWRLQuery("union", "C(i) -> sqwrl:select(0)").next());
  }

  @Test public void partialIntersectionDoesNotImplySuperClass() throws Exception
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    addOWLAxioms(ontology, SubClassOf(OWLManager.getOWLDataFactory().getOWLObjectIntersectionOf(C1, C2), C), ClassAssertion(C1, I));
    SQWRLQueryEngine engine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);
    Assert.assertFalse(engine.runSQWRLQuery("partial", "C(i) -> sqwrl:select(0)").next());
  }

  // Individual rule behavior, including negative cases, is covered by the Drools module's OWL2RLRuleTest.
  @Test public void CAX_SCO() throws SWRLParseException, SQWRLException, OWLOntologyCreationException
  {
    OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology();
    SQWRLQueryEngine queryEngine = SWRLAPIFactory.createSQWRLQueryEngine(ontology);

    addOWLAxioms(ontology, SubClassOf(C1, C2), ClassAssertion(C1, I));

    SQWRLResult result = queryEngine.runSQWRLQuery("q1", "C2(i) -> sqwrl:select(0)");

    Assert.assertTrue(result.next());
  }

}
