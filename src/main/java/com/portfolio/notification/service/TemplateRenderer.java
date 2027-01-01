package com.portfolio.notification.service;

import freemarker.core.HTMLOutputFormat;
import freemarker.core.TemplateClassResolver;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Map;

@Component
public class TemplateRenderer {

    public String render(String source, Map<String, String> data, boolean html) {
        try {
            Configuration config = new Configuration(Configuration.VERSION_2_3_33);
            // запрещаем шаблонам создавать Java-объекты
            config.setNewBuiltinClassResolver(TemplateClassResolver.ALLOWS_NOTHING_RESOLVER);
            if (html) {
                config.setOutputFormat(HTMLOutputFormat.INSTANCE);
            }
            StringWriter out = new StringWriter();
            new Template("message", new StringReader(source), config).process(data, out);
            return out.toString();
        } catch (IOException | TemplateException e) {
            throw new IllegalArgumentException("Ошибка шаблона: " + e.getMessage(), e);
        }
    }
}
