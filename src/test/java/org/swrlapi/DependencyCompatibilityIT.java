package org.swrlapi;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.async.ByteArrayFeeder;
import com.fasterxml.jackson.core.exc.StreamConstraintsException;
import org.drools.compiler.kproject.models.KieModuleModelImpl;
import org.junit.Test;
import org.kie.api.KieServices;
import org.kie.api.builder.model.KieBaseModel;
import org.kie.api.builder.model.KieModuleModel;
import org.kie.api.builder.model.KieSessionModel;
import org.kie.api.conf.EqualityBehaviorOption;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.formats.RDFJsonDocumentFormat;
import org.semanticweb.owlapi.formats.RDFJsonLDDocumentFormat;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDocumentFormat;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** Compatibility checks through the real OWLAPI/RDF4J and Drools dependency consumers. */
public class DependencyCompatibilityIT
{
  @Test public void rdfJsonRoundTripPreservesOntologyValues() throws Exception
  {
    roundTrip(new RDFJsonDocumentFormat());
  }

  @Test public void jsonLdRoundTripPreservesOntologyValues() throws Exception
  {
    roundTrip(new RDFJsonLDDocumentFormat());
  }

  private void roundTrip(OWLDocumentFormat format) throws Exception
  {
    OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
    OWLDataFactory factory = manager.getOWLDataFactory();
    OWLOntology ontology = manager.createOntology(IRI.create("urn:swrlapi:dependency-test"));
    var person = factory.getOWLNamedIndividual(IRI.create("urn:swrlapi:person"));
    var label = factory.getOWLDataProperty(IRI.create("urn:swrlapi:label"));
    var amount = factory.getOWLDataProperty(IRI.create("urn:swrlapi:amount"));
    manager.addAxiom(ontology, factory.getOWLDeclarationAxiom(person));
    manager.addAxiom(ontology, factory.getOWLDeclarationAxiom(label));
    manager.addAxiom(ontology, factory.getOWLDeclarationAxiom(amount));
    manager.addAxiom(ontology, factory.getOWLDataPropertyAssertionAxiom(label, person,
      factory.getOWLLiteral("café \"quoted\"\nsecond line", "fr")));
    manager.addAxiom(ontology, factory.getOWLDataPropertyAssertionAxiom(amount, person,
      factory.getOWLLiteral("1.50", factory.getOWLDatatype(IRI.create("http://www.w3.org/2001/XMLSchema#decimal")))));

    ByteArrayOutputStream output = new ByteArrayOutputStream();
    manager.saveOntology(ontology, format, output);
    assertTrue(output.size() > 0);
    OWLOntology copy = OWLManager.createOWLOntologyManager()
      .loadOntologyFromOntologyDocument(new ByteArrayInputStream(output.toByteArray()));
    assertEquals(ontology.getOntologyID(), copy.getOntologyID());
    assertEquals(ontology.getAxioms(), copy.getAxioms());
    assertEquals(2, copy.getDataPropertyAssertionAxioms(person).size());
  }

  @Test public void droolsConfigurationRoundTripsThroughXStream()
  {
    KieModuleModel original = KieServices.get().newKieModuleModel();
    original.setConfigurationProperty("drools.propertySpecific", "ALWAYS");
    KieBaseModel base = original.newKieBaseModel("rules").setDefault(true)
      .setEqualsBehavior(EqualityBehaviorOption.EQUALITY).addPackage("org.swrlapi.rules");
    base.newKieSessionModel("session").setDefault(true).setType(KieSessionModel.KieSessionType.STATEFUL);

    String xml = original.toXML();
    assertFalse(xml.isEmpty());
    KieModuleModel copy = KieModuleModelImpl.fromXML(xml);
    assertEquals("ALWAYS", copy.getConfigurationProperty("drools.propertySpecific"));
    assertEquals(Collections.singleton("rules"), copy.getKieBaseModels().keySet());
    KieBaseModel copiedBase = copy.getKieBaseModels().get("rules");
    assertTrue(copiedBase.isDefault());
    assertEquals(EqualityBehaviorOption.EQUALITY, copiedBase.getEqualsBehavior());
    assertEquals(Collections.singletonList("org.swrlapi.rules"), copiedBase.getPackages());
    assertEquals(Collections.singleton("session"), copiedBase.getKieSessionModels().keySet());
    assertTrue(copiedBase.getKieSessionModels().get("session").isDefault());
    assertEquals(KieSessionModel.KieSessionType.STATEFUL,
      copiedBase.getKieSessionModels().get("session").getType());
  }

  @Test public void jacksonEnforcesNumberLengthAcrossInputChunks() throws Exception
  {
    JsonFactory factory = JsonFactory.builder()
      .streamReadConstraints(StreamReadConstraints.builder().maxNumberLength(8).build()).build();
    // Normal chunked input must still work under the same constraint.
    try (JsonParser parser = factory.createNonBlockingByteArrayParser()) {
      ByteArrayFeeder feeder = (ByteArrayFeeder)parser.getNonBlockingInputFeeder();
      byte[] number = "1234567 ".getBytes(StandardCharsets.UTF_8);
      feeder.feedInput(number, 0, 4);
      assertEquals(JsonToken.NOT_AVAILABLE, parser.nextToken());
      feeder.feedInput(number, 4, number.length);
      assertEquals(JsonToken.VALUE_NUMBER_INT, parser.nextToken());
      assertEquals(1234567, parser.getIntValue());
    }
    try (JsonParser parser = factory.createNonBlockingByteArrayParser()) {
      ByteArrayFeeder feeder = (ByteArrayFeeder)parser.getNonBlockingInputFeeder();
      byte[] number = "123456789012345678901234567890 ".getBytes(StandardCharsets.UTF_8);
      for (int offset = 0; offset < number.length; offset += 4) {
        feeder.feedInput(number, offset, Math.min(offset + 4, number.length));
        JsonToken token;
        while ((token = parser.nextToken()) != JsonToken.NOT_AVAILABLE && token != null) {
          if (token.isNumeric())
            fail("Accepted an oversized number before checking the constraint");
        }
      }
      fail("Chunked input bypassed maxNumberLength");
    } catch (StreamConstraintsException expected) {
      assertTrue(expected.getMessage().contains("Number value length"));
    }
  }
}
