package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.vault.ImportException
import dev.akkraizen.mnema.core.vault.ImportFormat
import kotlin.test.Test

class ImporterFuzzTest {
    private val importer = MnemaImporter()

    private val samples = mapOf(
        ImportFormat.BITWARDEN_JSON to """
            {"encrypted":false,"folders":[{"id":"f","name":"Work"}],"items":[
              {"type":1,"name":"Mail","folderId":"f","notes":"n","login":{"username":"owner","password":"p1",
                "uris":[{"uri":"https://mail.example.test"}],"totp":"otpauth://totp/Mail:owner?secret=JBSWY3DPEHPK3PXP&issuer=Mail"}},
              {"type":3,"name":"Card","card":{"cardholderName":"Owner","number":"4111111111111111","expMonth":"12","expYear":"2030","code":"123"}}
            ]}
        """.trimIndent(),
        ImportFormat.KEEPASS_XML to """
            <?xml version="1.0" encoding="utf-8"?>
            <KeePassFile><Root><Group><Name>Root</Name>
              <Entry><String><Key>Title</Key><Value>Mail</Value></String><String><Key>UserName</Key><Value>owner</Value></String>
                <String><Key>Password</Key><Value ProtectInMemory="True">p1</Value></String><String><Key>URL</Key><Value>https://mail.example.test</Value></String></Entry>
            </Group></Root></KeePassFile>
        """.trimIndent(),
        ImportFormat.CSV to "name,url,username,password,note\nMail,https://mail.example.test,owner,p1,\"multi\nline\"\n",
        ImportFormat.GOOGLE_AUTHENTICATOR to "otpauth-migration://offline?data=CjEKCkhlbGxvId6tvu8SGG93bmVyQGV4YW1wbGUudGVzdBoHRXhhbXBsZSABKAEwAhACGAEgAA%3D%3D\n" +
            "otpauth://totp/Shop:me?secret=JBSWY3DPEHPK3PXP&issuer=Shop",
        ImportFormat.AEGIS_JSON to """
            {"version":1,"header":{"slots":null,"params":null},"db":{"version":3,"entries":[
              {"type":"totp","uuid":"1","name":"owner","issuer":"Example","note":"main","groups":["g1"],
               "info":{"secret":"JBSWY3DPEHPK3PXP","algo":"SHA256","digits":8,"period":30}}],"groups":[{"uuid":"g1","name":"Work"}]}}
        """.trimIndent(),
        ImportFormat.TWOFAS_JSON to """
            {"schemaVersion":4,"groups":[{"id":"g","name":"Personal"}],"services":[
              {"name":"Example","secret":"JBSWY3DPEHPK3PXP","groupId":"g","otp":{"account":"owner","issuer":"Example","digits":6,"period":30,"algorithm":"SHA1","tokenType":"TOTP"}}]}
        """.trimIndent(),
    )

    @Test
    fun `every importer rejects mutated files only with an import error`() {
        for ((format, sample) in samples) {
            val original = sample.encodeToByteArray()
            importer.parse(format, original)
            ByteMutations.rejectOnlyWith<ImportException>(original) { importer.parse(format, it) }
        }
    }
}
