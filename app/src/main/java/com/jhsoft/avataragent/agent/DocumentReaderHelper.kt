package com.jhsoft.avataragent.agent

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.util.zip.ZipInputStream

object DocumentReaderHelper {
    private var pdfInitialized = false

    fun extractTextFromUri(context: Context, uri: Uri): String {
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val path = uri.toString().lowercase()
        return try {
            when {
                mime.contains("pdf") || path.endsWith(".pdf") -> {
                    if (!pdfInitialized) {
                        PDFBoxResourceLoader.init(context.applicationContext)
                        pdfInitialized = true
                    }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        PDDocument.load(stream).use { doc ->
                            val stripper = PDFTextStripper()
                            stripper.startPage = 1
                            stripper.endPage = minOf(doc.numberOfPages, 8)
                            stripper.getText(doc).trim().take(5000)
                        }
                    } ?: "PDF খোলা যায়নি।"
                }
                mime.contains("wordprocessingml") || path.endsWith(".docx") -> {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        ZipInputStream(stream).use { zis ->
                            var entry = zis.nextEntry
                            while (entry != null) {
                                if (entry.name == "word/document.xml") {
                                    val xml = zis.bufferedReader().readText()
                                    return xml.replace(Regex("<[^>]+>"), " ")
                                        .replace(Regex("\\s+"), " ")
                                        .trim()
                                        .take(5000)
                                }
                                entry = zis.nextEntry
                            }
                        }
                    }
                    "DOCX পড়া যায়নি।"
                }
                else -> {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()?.take(5000)
                        ?: "ফাইল পড়া যায়নি।"
                }
            }
        } catch (e: Exception) {
            DebugLogStore.log("DocReader", "Error: ${e.message}")
            "ডকুমেন্ট পড়তে সমস্যা হয়েছে: ${e.localizedMessage}"
        }
    }
}
