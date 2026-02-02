package com.example.templating;

import com.example.books.Book;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public class MiniThyme {
    private final Path templateRoot;
    public MiniThyme(Path templateRoot) {
        this.templateRoot = templateRoot;
    }

    public String render(String template, Map<String, Object> model) throws Exception {
        Path p = templateRoot.resolve(template + ".html");
        String html = Files.readString(p, StandardCharsets.UTF_8);
        html = renderEach(html, model);
        html = renderVars(html, model);
        return html;
    }

    private String renderVars(String html, Map<String, Object> model) {
        for (Map.Entry<String, Object> e : model.entrySet()) {
            String key = e.getKey();
            String val = String.valueOf(e.getValue());
            html = html.replace("${" + key + "}", escape(val));
        }
        return html;
    }

    @SuppressWarnings("unchecked")
    private String renderEach(String html, Map<String, Object> model) {
        // Pattern: <!-- th:each="b: ${books}" --> ... <!-- th:endeach -->
        String start = "<!-- th:each=\"";
        String end = "<!-- th:endeach -->";
        int sIdx;
        while ((sIdx = html.indexOf(start)) >= 0) {
            int sClose = html.indexOf("\" -->", sIdx);
            if (sClose < 0) break;
            String decl = html.substring(sIdx + start.length(), sClose);
            int blockStart = sClose + 5;
            int eIdx = html.indexOf(end, blockStart);
            if (eIdx < 0) break;
            String block = html.substring(blockStart, eIdx);

            String[] parts = decl.split(":");
            String var = parts[0].trim();
            String listExpr = parts[1].trim(); // ${books}
            String listKey = listExpr.replace("${", "").replace("}", "");
            Object listObj = model.get(listKey);

            StringBuilder out = new StringBuilder();
            if (listObj instanceof List<?> list) {
                for (Object item : list) {
                    String rendered = block;
                    if (item instanceof Book b) {
                        rendered = rendered.replace("${" + var + ".id}", String.valueOf(b.getId()));
                        rendered = rendered.replace("${" + var + ".title}", escape(b.getTitle()));
                        rendered = rendered.replace("${" + var + ".author}", escape(b.getAuthor()));
                    }
                    out.append(rendered);
                }
            }

            html = html.substring(0, sIdx) + out + html.substring(eIdx + end.length());
        }
        return html;
    }

    private String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
