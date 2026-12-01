
package cl.rutaexpress.kafkaadmin;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.KafkaFuture;
import org.apache.kafka.common.Node;
import org.apache.kafka.common.TopicPartitionInfo;
import org.apache.kafka.common.config.ConfigResource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class KafkaAdminServiceTest {

    private AdminClient adminClient;
    private KafkaAdminService service;

    @BeforeEach
    void setUp() {
        adminClient = mock(AdminClient.class);
        service = new KafkaAdminService(adminClient);
    }

    @Test
    void debeListarTopics() {

        ListTopicsResult result =
                mock(ListTopicsResult.class);

        when(adminClient.listTopics()).thenReturn(result);

        when(result.names()).thenReturn(
                KafkaFuture.completedFuture(
                        Set.of("shipments.events", "audit.timeline")
                )
        );

        assertEquals(
                Set.of("shipments.events", "audit.timeline"),
                service.listarTopics()
        );
    }

    @Test
    void debeCrearTopic() {

        CreateTopicsResult result =
                mock(CreateTopicsResult.class);

        when(adminClient.createTopics(anyCollection()))
                .thenReturn(result);

        when(result.all()).thenReturn(
                KafkaFuture.completedFuture(null)
        );

        assertDoesNotThrow(() ->
                service.crearTopic("test.admin", 3, 3)
        );

        verify(adminClient).createTopics(
                argThat(topics ->
                        topics.size() == 1
                        && topics.iterator().next().name()
                                .equals("test.admin")
                        && topics.iterator().next()
                                .numPartitions() == 3
                        && topics.iterator().next()
                                .replicationFactor() == 3
                )
        );
    }

    @Test
    void debeRechazarTopicInvalido() {

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.crearTopic("topic invalido", 3, 3)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode()
        );

        verifyNoInteractions(adminClient);
    }

    @Test
    void debeProtegerTopicsDelSistema() {

        for (String topic : List.of(
                "shipments.events",
                "audit.timeline",
                "shipments.events.audit.DLT",
                "shipments.events.reports.DLT"
        )) {

            ResponseStatusException error = assertThrows(
                    ResponseStatusException.class,
                    () -> service.eliminarTopic(topic)
            );

            assertEquals(
                    HttpStatus.FORBIDDEN,
                    error.getStatusCode()
            );
        }

        verifyNoInteractions(adminClient);
    }

    @Test
    void debeEliminarTopicDePrueba() {

        DeleteTopicsResult result =
                mock(DeleteTopicsResult.class);

        when(adminClient.deleteTopics(List.of("test.admin")))
                .thenReturn(result);

        when(result.all()).thenReturn(
                KafkaFuture.completedFuture(null)
        );

        assertDoesNotThrow(() ->
                service.eliminarTopic("test.admin")
        );

        verify(adminClient)
                .deleteTopics(List.of("test.admin"));
    }

    @Test
    void debeAumentarParticiones() {

        DescribeTopicsResult descripcion =
                mock(DescribeTopicsResult.class);

        Node broker = new Node(1, "localhost", 9092);

        TopicDescription topic = new TopicDescription(
                "test.admin",
                false,
                List.of(
                        new TopicPartitionInfo(
                                0,
                                broker,
                                List.of(broker),
                                List.of(broker)
                        )
                )
        );

        when(adminClient.describeTopics(List.of("test.admin")))
                .thenReturn(descripcion);

        when(descripcion.allTopicNames()).thenReturn(
                KafkaFuture.completedFuture(
                        Map.of("test.admin", topic)
                )
        );

        CreatePartitionsResult result =
                mock(CreatePartitionsResult.class);

        when(adminClient.createPartitions(anyMap()))
                .thenReturn(result);

        when(result.all()).thenReturn(
                KafkaFuture.completedFuture(null)
        );

        assertDoesNotThrow(() ->
                service.modificarParticiones("test.admin", 3)
        );

        verify(adminClient).createPartitions(
                argThat(particiones ->
                        particiones.containsKey("test.admin")
                        && particiones.get("test.admin")
                                .totalCount() == 3
                )
        );
    }

    @Test
    void debeModificarConfiguracionPermitida() {

        AlterConfigsResult result =
                mock(AlterConfigsResult.class);

        when(adminClient.incrementalAlterConfigs(anyMap()))
                .thenReturn(result);

        when(result.all()).thenReturn(
                KafkaFuture.completedFuture(null)
        );

        assertDoesNotThrow(() ->
                service.modificarConfiguracion(
                        "test.admin",
                        Map.of("retention.ms", "86400000")
                )
        );

        ConfigResource resource = new ConfigResource(
                ConfigResource.Type.TOPIC,
                "test.admin"
        );

        verify(adminClient).incrementalAlterConfigs(
                argThat(configs ->
                        configs.containsKey(resource)
                        && configs.get(resource).stream()
                                .anyMatch(op ->
                                        op.configEntry().name()
                                                .equals("retention.ms")
                                        && op.configEntry().value()
                                                .equals("86400000")
                                )
                )
        );
    }

    @Test
    void debeRechazarConfiguracionNoPermitida() {

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.modificarConfiguracion(
                        "test.admin",
                        Map.of("config.invalida", "123")
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode()
        );

        verifyNoInteractions(adminClient);
    }

    @Test
    void debeConsultarBrokers() {

        DescribeClusterResult result =
                mock(DescribeClusterResult.class);

        Node broker1 = new Node(1, "kafka-1", 9092);
        Node broker2 = new Node(2, "kafka-2", 9093);
        Node broker3 = new Node(3, "kafka-3", 9094);

        when(adminClient.describeCluster())
                .thenReturn(result);

        when(result.nodes()).thenReturn(
                KafkaFuture.completedFuture(
                        List.of(broker1, broker2, broker3)
                )
        );

        when(result.controller()).thenReturn(
                KafkaFuture.completedFuture(broker1)
        );

        when(result.clusterId()).thenReturn(
                KafkaFuture.completedFuture("cluster-test")
        );

        Map<String, Object> respuesta =
                service.consultarBrokers();

        assertEquals(3, respuesta.get("brokerCount"));
        assertEquals(1, respuesta.get("controllerId"));
        assertEquals("cluster-test", respuesta.get("clusterId"));
    }
}
