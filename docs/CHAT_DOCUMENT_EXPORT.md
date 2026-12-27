# Chat Phase E.3 — Document export (v1.6.2, code 75)

A complete fenced `geverna-document` block in an assistant response becomes a document card. The body is validated before export; regular programming fences are unchanged. Example:

````markdown
```geverna-document
filename: sales.xlsx
Month,Sales
January,12000
February,18000
```
````

- PDF, DOCX and TXT: plain text paragraphs. PDF uses Android PdfDocument/StaticLayout with A4 pagination and page numbers; DOCX uses a minimal Office Open XML package.
- CSV and XLSX: comma-separated rows of equal width. Use double quotes around fields containing commas, quotes or newlines, doubling embedded quotes. XLSX writes one Data sheet, with unambiguous numeric cells and literal strings otherwise. No formula or macro execution. CSV fields that appear to begin with spreadsheet formulas are rejected; use XLSX for literal formula-like text.
- JSON: strict JSON syntax (nesting up to 32), saved as UTF-8. TXT also uses UTF-8; line endings are normalized.
- Limit: 16,384 UTF-16 units per body; 2 MiB output; 30 PDF pages; 200 rows, 32 columns, 2,048 characters per cell. Names must be safe ASCII file names with supported lower-case extensions. Invalid documents offer source/preview without export actions. Very large or incomplete fences fall back to the existing code/text display.
- Preview displays extracted source content, not rendered page layout. Save generates before opening Android's CreateDocument picker; Open and Share create a temporary copy in the narrowly scoped document_exports cache path, shared via a read-only content URI. Older cache directories are removed when preparing another shared file (24 hours, up to 32 directories); saved files are not affected. No document is uploaded by the generator. Opening or sharing with another app is explicit and subject to that app's privacy practices.
- Cloud system instructions advertise the format. Local/Ollama models may need a manual prompt. The same parser handles compatible outputs from all providers. Generated files can be recreated from complete chat responses; no database migration or new dependency.
- Advanced Word styles, images, native spreadsheet formulas, multi-sheet export, PDF OCR and exact visual fidelity are outside this preview. PDF font coverage/extractability, SAF, FileProvider, rotation handling and real Compose build require Android acceptance testing. Save may be interrupted by navigation/process death; retry if necessary.

## Local smoke test

From project root (Kotlin/JVM compiler required):

```sh
BASE=app/src/main/kotlin/com/geverna/presentation/ui/chat
kotlinc "$BASE"/{ChatDocumentExport,ChatDocumentImport,ChatOfficeReader,ChatArtifact,ChatVisualData,ChatDiagram,BoundedTextLayout}.kt scripts/tests/ChatDocumentExportSmoke.kt -d /tmp/geverna-export-tests.jar
kotlin -classpath /tmp/geverna-export-tests.jar com.geverna.presentation.ui.chat.ChatDocumentExportSmokeKt /tmp/geverna-export-fixtures
```

The smoke test verifies the PDF adapter using simulated bytes; it does not exercise Android PdfDocument. Use Android's build/acceptance tests for PDF rendering, external apps and export UI.
