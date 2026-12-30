package eu.dc4eu.gateway.elmo;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Iterator;

import javax.xml.XMLConstants;
import javax.xml.crypto.dsig.Reference;
import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMValidateContext;
import javax.xml.parsers.DocumentBuilderFactory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

public class CertificateHelper {
	private static final Logger logger = LoggerFactory.getLogger(CertificateHelper.class);

	private static X509Certificate getCertificate(String certString) throws IOException, GeneralSecurityException {
		InputStream is = new ByteArrayInputStream(certString.getBytes());
		CertificateFactory cf = CertificateFactory.getInstance("X.509");
		X509Certificate cert = (X509Certificate) cf.generateCertificate(is);
		is.close();
		return cert;
	}

	public static boolean verifySignature(String certificate, String data) {
		// Create a DOM XMLSignatureFactory that will be used to generate the enveloped signature.
		XMLSignatureFactory fac = XMLSignatureFactory.getInstance("DOM");


		logger.warn("Verifierar signatur med certifikatet {}...", certificate.substring(28, 38));

		try {
			// Instantiate the document to be signed.
			DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
			dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			dbf.setNamespaceAware(true);
			InputStream is = new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8)); // StandardCharsets.ISO_8859_1
			Document doc = dbf.newDocumentBuilder().parse(is, StandardCharsets.UTF_8.displayName());

			// Find Signature element.
			NodeList nl = doc.getElementsByTagNameNS(XMLSignature.XMLNS, "Signature");
			if (nl.getLength() == 0) {
				logger.warn("Cannot find Signature element");
				return false;
			}

			X509Certificate cert = getCertificate(certificate);
			PublicKey pubKey = cert.getPublicKey();
			DOMValidateContext valContext = new DOMValidateContext(pubKey, nl.item(0));

			// TODO LTRE-59918 Tag bort detta när alla länder bytt från sha1 till sha256
			valContext.setProperty("org.jcp.xml.dsig.secureValidation", false);

			// Unmarshal the XMLSignature.
			XMLSignature signature = fac.unmarshalXMLSignature(valContext);

			// Validate the XMLSignature.
			boolean coreValidity = signature.validate(valContext);

			// Check core validation status.
			if (!coreValidity) {
				logger.error("Signature failed core validation");
				boolean sv = signature.getSignatureValue().validate(valContext);
				logger.error("signature validation status: " + sv);
				if (!sv) {
					// Check the validation status of each Reference.
					Iterator<?> i = signature.getSignedInfo().getReferences().iterator();
					for (int j = 0; i.hasNext(); j++) {
						boolean refValid = ((Reference) i.next()).validate(valContext);
						logger.info("ref[{}] validity status: {}", j, refValid);
					}
				}
			}

			return coreValidity;
		} catch (Exception e) {
			logger.warn("Exception", e);
		}
		return false;
	}
}
