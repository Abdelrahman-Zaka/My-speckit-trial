package com.example.fbradioprobe;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** T005: constitution I – forbidden permissions must never appear in the source manifest. */
public class ManifestGuardTest {

    private static final String[] FORBIDDEN = {
            "READ_PRECISE_PHONE_STATE", "READ_PRIVILEGED_PHONE_STATE", "MODIFY_PHONE_STATE"};

    @Test
    public void manifestHasNoForbiddenPermissions() throws Exception {
        File manifest = new File("src/main/AndroidManifest.xml");
        assertTrue("manifest not found from " + new File(".").getAbsolutePath(), manifest.isFile());
        String xml = new String(Files.readAllBytes(manifest.toPath()), StandardCharsets.UTF_8);
        for (String p : FORBIDDEN) {
            assertFalse("Forbidden permission in manifest: " + p, xml.contains(p));
        }
        assertFalse("Signature-level protection requested", xml.contains("protectionLevel=\"signature"));
    }
}
