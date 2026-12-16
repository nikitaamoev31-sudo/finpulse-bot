package ru.amoev.finpulse.rates.cbr;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import ru.amoev.finpulse.common.ApiUnavailableException;
import ru.amoev.finpulse.rates.RatePoint;

/**
 * Разбор XML ЦБ РФ (XML_daily.asp и XML_dynamic.asp).
 * Парсер настроен без DTD и внешних сущностей — защита от XXE.
 */
public final class CbrXmlParser {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private CbrXmlParser() {}

    public static CbrDaily parseDaily(byte[] xml) {
        Element root = parse(xml).getDocumentElement();
        LocalDate date = parseDate(root.getAttribute("Date"));
        Map<String, CbrValute> valutes = new LinkedHashMap<>();
        NodeList nodes = root.getElementsByTagName("Valute");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element v = (Element) nodes.item(i);
            String code = text(v, "CharCode");
            BigDecimal perUnit = perUnit(v);
            valutes.put(code, new CbrValute(v.getAttribute("ID"), code, text(v, "Name"), perUnit));
        }
        if (valutes.isEmpty()) {
            throw new ApiUnavailableException("ЦБ вернул пустой список курсов");
        }
        return new CbrDaily(date, valutes);
    }

    public static List<RatePoint> parseDynamic(byte[] xml) {
        Element root = parse(xml).getDocumentElement();
        NodeList records = root.getElementsByTagName("Record");
        List<RatePoint> points = new ArrayList<>(records.getLength());
        for (int i = 0; i < records.getLength(); i++) {
            Element r = (Element) records.item(i);
            points.add(new RatePoint(parseDate(r.getAttribute("Date")), perUnit(r)));
        }
        return points;
    }

    /** VunitRate — курс за 1 единицу; в старых ответах его нет, тогда Value / Nominal. */
    private static BigDecimal perUnit(Element e) {
        String unitRate = optionalText(e, "VunitRate");
        if (unitRate != null) {
            return decimal(unitRate);
        }
        BigDecimal value = decimal(text(e, "Value"));
        BigDecimal nominal = decimal(text(e, "Nominal"));
        return value.divide(nominal, MathContext.DECIMAL64);
    }

    private static Document parse(byte[] xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(null);
            return builder.parse(new ByteArrayInputStream(xml));
        } catch (Exception e) {
            throw new ApiUnavailableException("ЦБ вернул некорректный XML", e);
        }
    }

    private static String text(Element parent, String tag) {
        String value = optionalText(parent, tag);
        if (value == null) {
            throw new ApiUnavailableException("В ответе ЦБ нет поля " + tag);
        }
        return value;
    }

    private static String optionalText(Element parent, String tag) {
        NodeList list = parent.getElementsByTagName(tag);
        return list.getLength() == 0 ? null : list.item(0).getTextContent().trim();
    }

    private static BigDecimal decimal(String raw) {
        try {
            return new BigDecimal(raw.replace(',', '.').replace(" ", ""));
        } catch (NumberFormatException e) {
            throw new ApiUnavailableException("ЦБ вернул некорректное число: " + raw, e);
        }
    }

    private static LocalDate parseDate(String raw) {
        try {
            return LocalDate.parse(raw, DATE);
        } catch (DateTimeParseException e) {
            throw new ApiUnavailableException("ЦБ вернул некорректную дату: " + raw, e);
        }
    }
}
