package org.swrlapi;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.AddImport;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.swrlapi.factory.SWRLAPIFactory;
import org.swrlapi.sqwrl.SQWRLQueryEngine;
import org.swrlapi.sqwrl.SQWRLResult;
import org.swrlapi.sqwrl.values.SQWRLEntityResultValue;

import java.util.Arrays;
import java.util.Collection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(Parameterized.class)
public class OntologyBuiltInImportsIT
{
  private static final String NS = "urn:built-in-imports#";
  private final String builtIn;
  private final String body;

  public OntologyBuiltInImportsIT(String builtIn, String body)
  {
    this.builtIn = builtIn;
    this.body = body;
  }

  @Parameterized.Parameters(name = "{0}") public static Collection<Object[]> builtIns()
  {
    return Arrays.asList(new Object[][] {
      { "abox:caa", "abox:caa(Person, ?value)" },
      { "tbox:sca", "tbox:sca(?value, Person)" },
      { "rbox:topa", "rbox:topa(?value)" }
    });
  }

  @Test public void queryDeduplicatesImportsAndReflectsChangesOnEveryRun() throws Exception
  {
    OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
    OWLDataFactory df = manager.getOWLDataFactory();
    OWLOntology root = manager.createOntology();
    OWLOntology imported = manager.createOntology(IRI.create("urn:built-in-imports:imported"));
    OWLOntology leaf = manager.createOntology(IRI.create("urn:built-in-imports:leaf"));
    OWLOntology unrelated = manager.createOntology();
    manager.applyChange(new AddImport(root, df.getOWLImportsDeclaration(imported.getOntologyID().getOntologyIRI().get())));
    manager.applyChange(new AddImport(imported, df.getOWLImportsDeclaration(leaf.getOntologyID().getOntologyIRI().get())));
    manager.addAxiom(root, df.getOWLDeclarationAxiom(df.getOWLClass(IRI.create(NS + "Person"))));
    OWLAxiom a = axiom(df, "A");
    OWLAxiom b = axiom(df, "B");
    manager.addAxiom(root, a);
    manager.addAxiom(imported, a);
    manager.addAxiom(leaf, b);
    manager.addAxiom(unrelated, axiom(df, "Excluded"));
    SQWRLQueryEngine engine = SWRLAPIFactory.createSQWRLQueryEngine(root, SWRLAPIFactory.createIRIResolver(NS));
    engine.createSQWRLQuery("imports", body + " -> sqwrl:select(?value) ^ sqwrl:orderBy(?value)");

    assertRows(engine.runSQWRLQuery("imports"), "A", "B");
    manager.removeAxiom(root, a);
    assertRows(engine.runSQWRLQuery("imports"), "A", "B");
    manager.removeAxiom(imported, a);
    assertRows(engine.runSQWRLQuery("imports"), "B");
    manager.removeAxiom(leaf, b);
    assertRows(engine.runSQWRLQuery("imports"));
    manager.addAxiom(leaf, b);
    assertRows(engine.runSQWRLQuery("imports"), "B");
  }

  private OWLAxiom axiom(OWLDataFactory df, String name)
  {
    IRI iri = IRI.create(NS + name);
    OWLClass person = df.getOWLClass(IRI.create(NS + "Person"));
    switch (builtIn) {
    case "abox:caa":
      return df.getOWLClassAssertionAxiom(person, df.getOWLNamedIndividual(iri));
    case "tbox:sca":
      return df.getOWLSubClassOfAxiom(df.getOWLClass(iri), person);
    case "rbox:topa":
      return df.getOWLTransitiveObjectPropertyAxiom(df.getOWLObjectProperty(iri));
    default:
      throw new IllegalArgumentException(builtIn);
    }
  }

  private void assertRows(SQWRLResult result, String... names) throws Exception
  {
    assertEquals(names.length, result.getNumberOfRows());
    for (String name : names) {
      assertTrue(result.next());
      assertEquals(IRI.create(NS + name), ((SQWRLEntityResultValue)result.getValue(0)).getIRI());
    }
    assertFalse(result.next());
  }
}
