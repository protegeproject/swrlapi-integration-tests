package org.swrlapi;

import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.formats.RDFXMLDocumentFormat;
import org.semanticweb.owlapi.model.AddImport;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLLiteral;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.sqwrl.SQWRLQueryEngine;
import org.swrlapi.sqwrl.SQWRLResult;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Regression coverage for OWLAPI boundaries, using an isolated manager per test. */
public class OWLAPICompatibilityIT
{
  private static final String NS = "http://swrlapi.org/compatibility#";

  @Test public void queryIncludesFactsFromImportedOntology() throws Exception
  {
    OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
    OWLDataFactory factory = manager.getOWLDataFactory();
    OWLOntology root = manager.createOntology(IRI.create("urn:swrlapi:root"));
    IRI importedIRI = IRI.create("urn:swrlapi:imported");
    OWLOntology imported = manager.createOntology(importedIRI);
    OWLClass person = factory.getOWLClass(IRI.create(NS + "Person"));
    OWLNamedIndividual alice = factory.getOWLNamedIndividual(IRI.create(NS + "Alice"));
    manager.addAxiom(imported, factory.getOWLDeclarationAxiom(person));
    manager.addAxiom(imported, factory.getOWLClassAssertionAxiom(person, alice));
    manager.applyChange(new AddImport(root, factory.getOWLImportsDeclaration(importedIRI)));

    SQWRLQueryEngine engine = SWRLAPIFactory.createSQWRLQueryEngine(root,
      SWRLAPIFactory.createIRIResolver(NS));
    SQWRLResult result = engine.runSQWRLQuery("imported", "Person(?p) -> sqwrl:select(?p)");

    assertEquals(1, result.getNumberOfRows());
    assertTrue(result.next());
    assertEquals(alice.getIRI(), result.getNamedIndividual(0).getIRI());
    assertFalse(result.next());
  }

  @Test public void queryReflectsAxiomAdditionsAndRemovalsAfterEngineCreation() throws Exception
  {
    OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
    OWLDataFactory factory = manager.getOWLDataFactory();
    OWLOntology ontology = manager.createOntology();
    OWLClass person = factory.getOWLClass(IRI.create(NS + "Person"));
    OWLNamedIndividual alice = factory.getOWLNamedIndividual(IRI.create(NS + "Alice"));
    manager.addAxiom(ontology, factory.getOWLDeclarationAxiom(person));
    SQWRLQueryEngine engine = SWRLAPIFactory.createSQWRLQueryEngine(ontology,
      SWRLAPIFactory.createIRIResolver(NS));
    engine.createSQWRLQuery("people", "Person(?p) -> sqwrl:select(?p)");
    assertEquals(0, engine.runSQWRLQuery("people").getNumberOfRows());

    OWLAxiom assertion = factory.getOWLClassAssertionAxiom(person, alice);
    manager.addAxiom(ontology, assertion);
    SQWRLResult result = engine.runSQWRLQuery("people");
    assertEquals(1, result.getNumberOfRows());
    assertTrue(result.next());
    assertEquals(alice.getIRI(), result.getNamedIndividual(0).getIRI());

    manager.removeAxiom(ontology, assertion);
    assertEquals(0, engine.runSQWRLQuery("people").getNumberOfRows());
  }

  @Test public void languageTaggedLiteralSurvivesSerializationAndQuery() throws Exception
  {
    OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
    OWLDataFactory factory = manager.getOWLDataFactory();
    OWLOntology ontology = manager.createOntology();
    OWLDataProperty label = factory.getOWLDataProperty(IRI.create(NS + "label"));
    OWLNamedIndividual alice = factory.getOWLNamedIndividual(IRI.create(NS + "Alice"));
    OWLLiteral literal = factory.getOWLLiteral("bonjour", "fr");
    manager.addAxiom(ontology, factory.getOWLDeclarationAxiom(label));
    manager.addAxiom(ontology, factory.getOWLDataPropertyAssertionAxiom(label, alice, literal));

    ByteArrayOutputStream output = new ByteArrayOutputStream();
    RDFXMLDocumentFormat format = new RDFXMLDocumentFormat();
    format.setDefaultPrefix(NS);
    manager.saveOntology(ontology, format, output);
    OWLOntology reloaded = OWLManager.createOWLOntologyManager()
      .loadOntologyFromOntologyDocument(new ByteArrayInputStream(output.toByteArray()));
    SQWRLQueryEngine engine = SWRLAPIFactory.createSQWRLQueryEngine(reloaded,
      SWRLAPIFactory.createIRIResolver(NS));
    SQWRLResult result = engine.runSQWRLQuery("labels", "label(?p, ?value) -> sqwrl:select(?value)");

    assertEquals(1, result.getNumberOfRows());
    assertTrue(result.next());
    assertEquals(literal, result.getLiteral(0).getOWLLiteral());
    assertEquals("fr", result.getLiteral(0).getOWLLiteral().getLang());
  }

  @Test public void identicalTextInDifferentLanguagesRemainsDistinct() throws Exception
  {
    OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
    OWLDataFactory factory = manager.getOWLDataFactory();
    OWLOntology ontology = manager.createOntology();
    OWLDataProperty label = factory.getOWLDataProperty(IRI.create(NS + "label"));
    OWLNamedIndividual alice = factory.getOWLNamedIndividual(IRI.create(NS + "Alice"));
    manager.addAxiom(ontology, factory.getOWLDeclarationAxiom(label));
    for (String language : Arrays.asList("fr", "en"))
      manager.addAxiom(ontology, factory.getOWLDataPropertyAssertionAxiom(label, alice,
        factory.getOWLLiteral("chat", language)));

    SQWRLQueryEngine engine = SWRLAPIFactory.createSQWRLQueryEngine(ontology,
      SWRLAPIFactory.createIRIResolver(NS));
    SQWRLResult result = engine.runSQWRLQuery("labels",
      "label(?p, ?value) -> sqwrl:selectDistinct(?value)");

    assertEquals(2, result.getNumberOfRows());
    Set<String> languages = new HashSet<>();
    while (result.next()) {
      OWLLiteral value = result.getLiteral(0).getOWLLiteral();
      assertEquals("chat", value.getLiteral());
      languages.add(value.getLang());
    }
    assertEquals(new HashSet<>(Arrays.asList("fr", "en")), languages);
  }
}
