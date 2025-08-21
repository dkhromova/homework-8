package todoList;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.HttpResponse;
import org.apache.http.client.HttpClient;
import org.apache.http.client.methods.HttpDelete;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPatch;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.util.EntityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TodoListTests {

    private final static String URL = "https://todo-app-sky.herokuapp.com/";
    private HttpClient httpClient;

    @BeforeEach
    public void setUp() {
        httpClient = HttpClientBuilder.create().build();
    }

    // метод для создания задачи
    private int createTestTask(String title) throws IOException {
        HttpPost request = new HttpPost(URL);
        ObjectMapper mapper = new ObjectMapper();

        String jsonBody = "{ \"title\": \"" + title + "\"}";
        request.setEntity(new StringEntity(jsonBody, ContentType.APPLICATION_JSON));
        request.setHeader("Accept", "application/json");

        HttpResponse response = httpClient.execute(request);
        assertEquals(200, response.getStatusLine().getStatusCode());

        String responseBody = EntityUtils.toString(response.getEntity());
        JsonNode task = mapper.readTree(responseBody);
        return task.get("id").asInt();
    }

    // Проверяем получение списка задач: пришел код 200, тело ответа совпадает
    @Test
    @DisplayName("Получение списка")
    public void testGetTasksList() throws IOException {

        HttpGet request = new HttpGet(URL);
        HttpResponse response = httpClient.execute(request);

        int statusCode = response.getStatusLine().getStatusCode();
        assertEquals("Ожидаем код 200",200, statusCode);

        String responseBody = EntityUtils.toString(response.getEntity());

        ObjectMapper mapper = new ObjectMapper();
        JsonNode jsonNode = mapper.readTree(responseBody);

        assertTrue(jsonNode.isArray(), "Ожидаем массив объектов");
        assertTrue(jsonNode.size() > 0, "Ожидаем, что список не пустой");

        JsonNode first = jsonNode.get(0);
        assertTrue(first.has("id"), "У первого элемента должно быть поле id");
        assertTrue(first.has("title"), "У первого элемента должно быть поле title");
        assertTrue(first.has("completed"), "У первого элемента должно быть поле completed");
    }

    // Проверяем создание таски: пришел код 200, таска создана и добавлена в список
    @Test
    @DisplayName("Создание новой задачи")
    public void testCreateNewTask() throws IOException {
        HttpPost request = new HttpPost(URL);
        String jsonBody = "{ \"title\": \"test task\"}";
        request.setEntity(new StringEntity(jsonBody, ContentType.APPLICATION_JSON));

        HttpResponse response = httpClient.execute(request);

        int statusCode = response.getStatusLine().getStatusCode();
        assertEquals("Ожидаем код 200", 200, statusCode);

        String responseBody = EntityUtils.toString(response.getEntity());

        ObjectMapper mapper = new ObjectMapper();
        JsonNode jsonNode = mapper.readTree(responseBody);

        assertTrue(jsonNode.has("id"), "Ожидаем, что вернется id");
        assertEquals("Title должен совпадать", jsonNode.get("title").asText(), "test task");
        assertTrue(jsonNode.has("completed"), "Ожидаем наличие поля completed");

    }

    // Проверяем обновление задачи (переименование): пришел код 200, title обновился
    @Test
    @DisplayName("Переименование задачи")
    public void testUpdateTask() throws IOException {
        ObjectMapper mapper = new ObjectMapper();

        int taskId = createTestTask("Test Task");

        HttpPatch request = new HttpPatch(URL + taskId);
        String updateBody = "{ \"title\": \"update task\"}";
        request.setEntity(new StringEntity(updateBody, ContentType.APPLICATION_JSON));
        request.setHeader("Accept", "application/json");

        HttpResponse response = httpClient.execute(request);

        int statusCode = response.getStatusLine().getStatusCode();
        assertEquals("Ожидаем код 200 при обновлении задачи", 200, statusCode);

        String responseBody = EntityUtils.toString(response.getEntity());

        JsonNode jsonNode = mapper.readTree(responseBody);

        assertEquals("Ожидаем тот же id", taskId, jsonNode.get("id").asInt());
        assertEquals("Ожидаем обновлённый title", "update task", jsonNode.get("title").asText());

    }

    // Проверяем удаление задачи: приходит код 200, задачи нет в списке
    @Test
    @DisplayName("Удаление задачи")
    public void testDeleteTask() throws IOException {
        ObjectMapper mapper = new ObjectMapper();

        int taskId = createTestTask("Test Task");

        HttpDelete deleteRequest = new HttpDelete(URL + taskId);
        HttpResponse deleteResponse = httpClient.execute(deleteRequest);

        int statusCode = deleteResponse.getStatusLine().getStatusCode();
        assertEquals("Ожидаем код 200 при удалении задачи", 200, statusCode);

        // получаем список задач после удаления
        HttpGet getTasksAfter = new HttpGet(URL);
        HttpResponse responseAfter = httpClient.execute(getTasksAfter);
        String responseBodyAfter = EntityUtils.toString(responseAfter.getEntity());
        JsonNode tasksAfter = mapper.readTree(responseBodyAfter);

        // проверяем, что задачи больше нет
        boolean taskExistsAfter = false;
        for (JsonNode task : tasksAfter) {
            if (task.get("id").asInt() == taskId) {
                taskExistsAfter = true;
                break;
            }
        }
        assertFalse("После удаления задачи не должно быть в списке", taskExistsAfter);

    }

    // Проверяем отметку задачи выполненной: пришел код 200, completed сменился на true
    @Test
    @DisplayName("Отметка задачи выполненной")
    public void testDoneTask() throws IOException {
        ObjectMapper mapper = new ObjectMapper();

        int taskId = createTestTask("Test Task");

        HttpPatch request = new HttpPatch(URL + taskId);
        String updateBody = "{ \"completed\": true}";
        request.setEntity(new StringEntity(updateBody, ContentType.APPLICATION_JSON));
        request.setHeader("Accept", "application/json");

        HttpResponse response = httpClient.execute(request);

        int statusCode = response.getStatusLine().getStatusCode();
        assertEquals("Ожидаем код 200 при обновлении задачи", 200, statusCode);

        String patchResponseBody = EntityUtils.toString(response.getEntity());
        JsonNode updatedTask = mapper.readTree(patchResponseBody);

        assertEquals("ID должен совпадать", taskId, updatedTask.get("id").asInt());
        assertTrue(updatedTask.get("completed").asBoolean(), "Completed должен быть true");

    }

}

