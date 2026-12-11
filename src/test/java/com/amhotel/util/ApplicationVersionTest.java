package com.amhotel.util;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ApplicationVersionTest {
    @Test
    void manifestVersionMatchesMavenProjectVersion() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        Document pom = factory.newDocumentBuilder().parse(Path.of("pom.xml").toFile());
        String namespace = pom.getDocumentElement().getNamespaceURI();
        NodeList versions = pom.getDocumentElement().getElementsByTagNameNS(namespace, "version");

        assertNotNull(versions.item(0));
        assertEquals(ApplicationVersion.current(), versions.item(0).getTextContent().trim());
    }
}
