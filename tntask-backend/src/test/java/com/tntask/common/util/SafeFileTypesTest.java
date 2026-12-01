package com.tntask.common.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.*;

class SafeFileTypesTest {

    @Test
    @DisplayName("#133: Đuôi nguy hiểm (html, svg, js, xhtml) hoặc không có đuôi bị đổi thành bin")
    void storedExtension_DangerousExtension_BecomesBin() {
        assertEquals("bin", SafeFileTypes.storedExtension("x.html"));
        assertEquals("bin", SafeFileTypes.storedExtension("x.SVG"));
        assertEquals("bin", SafeFileTypes.storedExtension("x.js"));
        assertEquals("bin", SafeFileTypes.storedExtension("x.xhtml"));
        assertEquals("bin", SafeFileTypes.storedExtension("khong-co-duoi"));
        assertEquals("bin", SafeFileTypes.storedExtension("x."));
    }

    @Test
    @DisplayName("#133: Đuôi trong danh sách trắng được giữ, viết thường")
    void storedExtension_AllowedExtension_Kept() {
        assertEquals("pdf", SafeFileTypes.storedExtension("Bao Cao.PDF"));
        assertEquals("docx", SafeFileTypes.storedExtension("a.docx"));
        assertEquals("png", SafeFileTypes.storedExtension("a.b.png"));
    }

    @Test
    @DisplayName("#114: Chỉ ảnh, pdf, txt được xem inline; HTML, SVG, docx không")
    void inlineMediaType_OnlySafeTypes() {
        assertEquals(MediaType.IMAGE_PNG, SafeFileTypes.inlineMediaType("a.png").orElseThrow());
        assertEquals(MediaType.APPLICATION_PDF, SafeFileTypes.inlineMediaType("a.PDF").orElseThrow());
        assertTrue(SafeFileTypes.inlineMediaType("a.html").isEmpty());
        assertTrue(SafeFileTypes.inlineMediaType("a.svg").isEmpty());
        assertTrue(SafeFileTypes.inlineMediaType("a.docx").isEmpty());
        assertTrue(SafeFileTypes.inlineMediaType(null).isEmpty());
    }
}
