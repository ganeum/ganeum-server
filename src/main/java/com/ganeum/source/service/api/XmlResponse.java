package com.ganeum.source.service.api;

import com.ganeum.source.service.SourceException;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

public record XmlResponse(List<SourceRecord> records, Map<String, String> fields) {

    public static XmlResponse parse(byte[] xml, String recordTag) {
        List<SourceRecord> records = new ArrayList<>();
        Map<String, String> fields = new HashMap<>();
        Map<String, String> recordValues = null;
        StringBuilder text = new StringBuilder();
        try {
            XMLStreamReader reader = safeFactory().createXMLStreamReader(new ByteArrayInputStream(xml));
            while (reader.hasNext()) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    text.setLength(0);
                    if (reader.getLocalName().equals(recordTag)) {
                        recordValues = new HashMap<>();
                    }
                } else if (event == XMLStreamConstants.CHARACTERS || event == XMLStreamConstants.CDATA) {
                    text.append(reader.getText());
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    if (reader.getLocalName().equals(recordTag)) {
                        records.add(new SourceRecord(recordValues));
                        recordValues = null;
                    } else if (recordValues != null) {
                        recordValues.put(reader.getLocalName(), text.toString().strip());
                    } else {
                        fields.put(reader.getLocalName(), text.toString().strip());
                    }
                    text.setLength(0);
                }
            }
        } catch (XMLStreamException exception) {
            throw new SourceException("응답이 XML이 아니에요", exception);
        }
        return new XmlResponse(records, fields);
    }

    // 외부에서 온 XML이 서버의 파일을 읽게 하는 공격(XXE)을 막는다.
    private static XMLInputFactory safeFactory() {
        XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        return factory;
    }
}
