package dev.gustavogebhardt.hub.messaging.internal;

import dev.gustavogebhardt.hub.messaging.EventQueue;
import dev.gustavogebhardt.hub.shared.HubProperties;
import jakarta.annotation.PostConstruct;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.CreateQueueRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.QueueDoesNotExistException;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import tools.jackson.databind.json.JsonMapper;

@Component
public class SqsEventQueue implements EventQueue {

    private final HubProperties properties;
    private final JsonMapper jsonMapper;
    private SqsClient client;
    private String queueUrl;
    private String dlqUrl;

    public SqsEventQueue(HubProperties properties, JsonMapper jsonMapper) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
    }

    @PostConstruct
    void start() {
        var builder = SqsClient.builder()
                .region(Region.of(properties.aws().region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(properties.aws().accessKey(), properties.aws().secretKey())
                ));
        if (properties.aws().endpoint() != null && !properties.aws().endpoint().isBlank()) {
            builder.endpointOverride(URI.create(properties.aws().endpoint()));
        }
        this.client = builder.build();
        this.dlqUrl = ensureQueue(properties.aws().dlq());
        this.queueUrl = ensureQueue(properties.aws().queue());
    }

    @Override
    public void publish(String eventKey) {
        send(queueUrl, eventKey);
    }

    @Override
    public void publishToDlq(String eventKey) {
        send(dlqUrl, eventKey);
    }

    public List<Message> receive() {
        return client.receiveMessage(ReceiveMessageRequest.builder()
                .queueUrl(queueUrl)
                .maxNumberOfMessages(5)
                .waitTimeSeconds(1)
                .visibilityTimeout(30)
                .build()).messages();
    }

    public void delete(String receiptHandle) {
        client.deleteMessage(b -> b.queueUrl(queueUrl).receiptHandle(receiptHandle));
    }

    public void changeVisibility(String receiptHandle, int seconds) {
        client.changeMessageVisibility(b -> b.queueUrl(queueUrl).receiptHandle(receiptHandle).visibilityTimeout(seconds));
    }

    /** The message only points at the event. PostgreSQL stays the source of truth. */
    private void send(String url, String eventKey) {
        String body = jsonMapper.writeValueAsString(Map.of("eventKey", eventKey));
        client.sendMessage(SendMessageRequest.builder().queueUrl(url).messageBody(body).build());
    }

    private String ensureQueue(String name) {
        try {
            return client.getQueueUrl(GetQueueUrlRequest.builder().queueName(name).build()).queueUrl();
        } catch (QueueDoesNotExistException ex) {
            return client.createQueue(CreateQueueRequest.builder().queueName(name).build()).queueUrl();
        }
    }
}
