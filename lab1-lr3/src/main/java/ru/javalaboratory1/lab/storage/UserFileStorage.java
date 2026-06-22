package ru.javalaboratory1.lab.storage;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import ru.javalaboratory1.lab.domain.User;
import ru.javalaboratory1.lab.service.UserStore;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Хранилище пользователей в отдельном XML-файле (этап 5 — файловый режим).
 * <p>
 * Лежит отдельно от основного файла данных ({@code data.xml}), чтобы файл
 * пользователей не путался с файлом-снимком коллекции реагентов.
 * <p>
 * Формат — простой XML по образцу основного снимка.
 * Если файл не существует — считается, что пользователей пока нет.
 */
public class UserFileStorage implements UserStore {

    private final Path path;
    private long nextId = 1;

    public UserFileStorage(Path path) {
        this.path = path;
    }

    @Override
    public List<User> findAll() {
        if (!Files.exists(path)) {
            return new ArrayList<>();
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(path.toFile());
            Element root = doc.getDocumentElement();
            if (root == null || !"users".equals(root.getNodeName())) {
                throw new FileLoadException(
                        "Файл пользователей повреждён: ожидался корневой элемент <users>");
            }
            List<User> result = new ArrayList<>();
            long maxId = 0;
            NodeList nodes = root.getChildNodes();
            for (int i = 0; i < nodes.getLength(); i++) {
                Node node = nodes.item(i);
                if (node.getNodeType() != Node.ELEMENT_NODE || !"user".equals(node.getNodeName())) {
                    continue;
                }
                Element el = (Element) node;
                User user = new User();
                user.setId(parseLong(textOf(el, "id"), "id"));
                user.setLogin(requireText(el, "login"));
                user.setPasswordHash(requireText(el, "passwordHash"));
                String createdAt = textOf(el, "createdAt");
                if (createdAt != null && !createdAt.isEmpty()) {
                    user.setCreatedAt(Instant.parse(createdAt));
                }
                if (user.getId() > maxId) {
                    maxId = user.getId();
                }
                result.add(user);
            }
            nextId = maxId + 1;
            return result;
        } catch (FileLoadException e) {
            throw e;
        } catch (Exception e) {
            throw new FileLoadException(
                    "Не удалось прочитать файл пользователей '" + path + "': " + e.getMessage());
        }
    }

    @Override
    public void insert(User user) {
        if (user.getId() == 0) {
            user.setId(nextId++);
        } else if (user.getId() >= nextId) {
            nextId = user.getId() + 1;
        }
        List<User> all = findAllSafe();
        // удаляем устаревшую копию того же логина, если она там оказалась (защита от рассинхрона)
        all.removeIf(u -> u.getLogin().equals(user.getLogin()));
        all.add(user);
        saveAll(all);
    }

    private List<User> findAllSafe() {
        try {
            return new ArrayList<>(findAll());
        } catch (FileLoadException e) {
            // Если файл повреждён — лучше остановиться, а не молча затирать его.
            throw e;
        }
    }

    private void saveAll(List<User> users) {
        try {
            DocumentBuilder builder = DocumentBuilderFactory.newInstance().newDocumentBuilder();
            Document doc = builder.newDocument();
            Element root = doc.createElement("users");
            doc.appendChild(root);
            for (User user : users) {
                Element el = doc.createElement("user");
                appendText(doc, el, "id", String.valueOf(user.getId()));
                appendText(doc, el, "login", user.getLogin());
                appendText(doc, el, "passwordHash", user.getPasswordHash());
                if (user.getCreatedAt() != null) {
                    appendText(doc, el, "createdAt", user.getCreatedAt().toString());
                }
                root.appendChild(el);
            }
            Transformer transformer = TransformerFactory.newInstance().newTransformer();
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            transformer.transform(new DOMSource(doc), new StreamResult(path.toFile()));
        } catch (Exception e) {
            throw new FileLoadException(
                    "Не удалось записать файл пользователей '" + path + "': " + e.getMessage());
        }
    }

    private void appendText(Document doc, Element parent, String tag, String value) {
        Element child = doc.createElement(tag);
        child.setTextContent(value);
        parent.appendChild(child);
    }

    private String textOf(Element parent, String tag) {
        NodeList nodes = parent.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE && tag.equals(node.getNodeName())) {
                return node.getTextContent().trim();
            }
        }
        return null;
    }

    private String requireText(Element parent, String tag) {
        String value = textOf(parent, tag);
        if (value == null || value.isEmpty()) {
            throw new FileLoadException(
                    "Файл пользователей повреждён: у пользователя отсутствует поле <" + tag + ">");
        }
        return value;
    }

    private long parseLong(String value, String tag) {
        if (value == null) {
            throw new FileLoadException(
                    "Файл пользователей повреждён: у пользователя отсутствует поле <" + tag + ">");
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new FileLoadException(
                    "Файл пользователей повреждён: поле <" + tag + "> не является числом: '" + value + "'");
        }
    }
}
