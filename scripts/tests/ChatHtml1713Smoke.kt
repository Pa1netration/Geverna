package com.geverna.presentation.ui.chat

fun main() {
    var n = 0
    fun expect(ok: Boolean) { check(ok) { "HTML check ${n+1} failed" }; n++ }
    fun html(s: String) = sanitizeArtifact(ChatArtifact("html", s))
    val placeholder = html("""<img src="gambar.jpg" alt="Gambar JPEG" width="400" height="200">""")
    expect(placeholder?.contains("image not embedded") == true)
    expect(placeholder?.contains("src=\"gambar.jpg") == false)
    expect(standaloneArtifact("<img src='gambar.jpg'>")?.kind == "html")
    expect(html("<div style='display:grid;grid-template-columns:repeat(2,\n 1fr)'><mark>OK</mark><sup>2</sup></div>") != null)
    expect(html("<p>A<br>B<hr>C<wbr>D</p>") != null)
    expect(html("<table style='table-layout:fixed'><colgroup><col></colgroup><tr><td>42</td></tr></table>") != null)
    expect(html("<img src='data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAIAAABLbSncAAAAEklEQVR4nGP8z4AdMOEQH6QSAM1BAQ/oQeJvAAAAAElFTkSuQmCC'>")?.contains("<img src=") == true)
    expect(html("<img src='data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAAIAAgDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDi6KKK+ZP3E//Z'>")?.contains("<img src=") == true)
    expect(html("<img src='data:image/webp;base64,UklGRjwAAABXRUJQVlA4IDAAAADQAQCdASoIAAgAAUAmJaACdLoB+AADsAD+8ut//NgVzXPv9//S4P0uD9Lg/9KQAAA='>")?.contains("<img src=") == true)
    listOf("<img src='https://example.org/a.png'>", "<img src='file:///data/a.png'>", "<img src='../a.png'>", "<img src='content://a/b'>", "<img src='data:image/svg+xml;base64,AAAA'>", "<img src='data:image/png;base64,AAAA'>", "<img src='a.png' onerror='x()'>", "<img src='a.png' srcset='https://example.org/a.png'>", "<style>@import 'https://example.org';</style>", "<p style='background:url(https://example.org)'>x</p>", "<script/>", "<iframe/>", "<img src='a.png' width='9999'>").forEach { expect(html(it) == null) }
    expect(html("<p>safe</p>")?.contains("default-src 'none'; img-src data:") == true)
    println("$n HTML v1.7.13 checks passed")
}
