
package cl.rutaexpress.kafkaadmin;

import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.KafkaFuture;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.ConfigResource;
import org.apache.kafka.common.errors.*;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class KafkaAdminService {

    private final AdminClient adminClient;

    private static final Set<String> TOPICS_PROTEGIDOS = Set.of(
            "shipments.events",
            "audit.timeline",
            "shipments.events.audit.DLT",
            "shipments.events.reports.DLT"
    );

    private static final Set<String> CONFIGS_PERMITIDAS = Set.of(
            "retention.ms",
            "retention.bytes",
            "cleanup.policy",
            "segment.ms",
            "min.insync.replicas"
    );

    public KafkaAdminService(AdminClient adminClient) {
        this.adminClient = adminClient;
    }

    public Set<String> listarTopics() {
        return new TreeSet<>(
                esperar(adminClient.listTopics().names())
        );
    }

    public Map<String, Object> consultarTopic(String topic) {

        TopicDescription descripcion = esperar(
                adminClient.describeTopics(List.of(topic))
                        .allTopicNames()
        ).get(topic);

        List<Map<String, Object>> particiones = new ArrayList<>();

        descripcion.partitions().forEach(p -> {

            Map<String, Object> datos = new LinkedHashMap<>();

            datos.put("partition", p.partition());

            datos.put(
                    "leader",
                    p.leader() == null ? null : p.leader().id()
            );

            datos.put(
                    "replicas",
                    p.replicas().stream()
                            .map(n -> n.id()).toList()
            );

            datos.put(
                    "isr",
                    p.isr().stream()
                            .map(n -> n.id()).toList()
            );

            particiones.add(datos);
        });

        return Map.of(
                "name", descripcion.name(),
                "internal", descripcion.isInternal(),
                "partitionCount", particiones.size(),
                "partitions", particiones
        );
    }

    public void crearTopic(
            String nombre,
            int particiones,
            int replicas
    ) {

        validarNombre(nombre);

        if (particiones < 1 || replicas < 1
                || replicas > Short.MAX_VALUE) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Particiones o replicas invalidas"
            );
        }

        NewTopic topic = new NewTopic(
                nombre,
                particiones,
                (short) replicas
        );

        esperar(
                adminClient.createTopics(List.of(topic)).all()
        );
    }

    public void modificarParticiones(
            String topic,
            int particiones
    ) {

        validarNombre(topic);

        int actuales = (Integer) consultarTopic(topic)
                .get("partitionCount");

        if (particiones <= actuales) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Solo se permite aumentar las particiones"
            );
        }

        esperar(
                adminClient.createPartitions(
                        Map.of(
                                topic,
                                NewPartitions.increaseTo(particiones)
                        )
                ).all()
        );
    }

    public void eliminarTopic(String topic) {

        validarNombre(topic);

        if (TOPICS_PROTEGIDOS.contains(topic)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "No se puede eliminar un topic del sistema"
            );
        }

        esperar(
                adminClient.deleteTopics(List.of(topic)).all()
        );
    }

    public Map<String, String> consultarConfiguracion(
            String topic
    ) {

        ConfigResource resource = new ConfigResource(
                ConfigResource.Type.TOPIC,
                topic
        );

        Config config = esperar(
                adminClient.describeConfigs(List.of(resource))
                        .all()
        ).get(resource);

        Map<String, String> resultado = new TreeMap<>();

        config.entries().forEach(entry -> {

            if (!entry.isSensitive()) {
                resultado.put(entry.name(), entry.value());
            }
        });

        return resultado;
    }

    public void modificarConfiguracion(
            String topic,
            Map<String, String> cambios
    ) {

        validarNombre(topic);

        if (cambios == null || cambios.isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No se recibieron configuraciones"
            );
        }

        List<AlterConfigOp> operaciones = new ArrayList<>();

        cambios.forEach((nombre, valor) -> {

            if (!CONFIGS_PERMITIDAS.contains(nombre)
                    || valor == null || valor.isBlank()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Configuracion no permitida: " + nombre
                );
            }

            operaciones.add(
                    new AlterConfigOp(
                            new ConfigEntry(nombre, valor),
                            AlterConfigOp.OpType.SET
                    )
            );
        });

        ConfigResource resource = new ConfigResource(
                ConfigResource.Type.TOPIC,
                topic
        );

        esperar(
                adminClient.incrementalAlterConfigs(
                        Map.of(resource, operaciones)
                ).all()
        );
    }

    public Map<String, Object> consultarBrokers() {

        DescribeClusterResult cluster =
                adminClient.describeCluster();

        var nodos = esperar(cluster.nodes());

        var controller = esperar(cluster.controller());

        List<Map<String, Object>> brokers = nodos.stream()
                .map(nodo -> Map.<String, Object>of(
                        "id", nodo.id(),
                        "host", nodo.host(),
                        "port", nodo.port()
                ))
                .toList();

        Map<String, Object> resultado = new LinkedHashMap<>();

        resultado.put("clusterId", esperar(cluster.clusterId()));
        resultado.put("brokerCount", brokers.size());

        resultado.put(
                "controllerId",
                controller == null ? null : controller.id()
        );

        resultado.put("brokers", brokers);

        return resultado;
    }

    public List<String> listarConsumerGroups() {

        return esperar(
                adminClient.listConsumerGroups().all()
        ).stream()
                .map(ConsumerGroupListing::groupId)
                .sorted()
                .toList();
    }

    public record PartitionLag(
            String topic,
            int partition,
            Long committedOffset,
            long endOffset,
            Long lag
    ) {}

    public Map<String, Object> consultarLag(String groupId) {

        ConsumerGroupDescription grupo = esperar(
                adminClient.describeConsumerGroups(
                        List.of(groupId)
                ).all()
        ).get(groupId);

        Map<TopicPartition, OffsetAndMetadata> offsets =
                esperar(
                        adminClient.listConsumerGroupOffsets(groupId)
                                .partitionsToOffsetAndMetadata()
                );

        Set<TopicPartition> particiones =
                new HashSet<>(offsets.keySet());

        grupo.members().forEach(member ->
                particiones.addAll(
                        member.assignment().topicPartitions()
                )
        );

        Map<TopicPartition, OffsetSpec> solicitud =
                new HashMap<>();

        particiones.forEach(partition ->
                solicitud.put(partition, OffsetSpec.latest())
        );

        Map<TopicPartition,
                ListOffsetsResult.ListOffsetsResultInfo> finales =
                solicitud.isEmpty()
                        ? Map.of()
                        : esperar(
                                adminClient.listOffsets(solicitud).all()
                        );

        List<PartitionLag> resultados = new ArrayList<>();

        long totalLag = 0;
        int particionesSinOffset = 0;

        for (TopicPartition partition : particiones) {

            OffsetAndMetadata offset = offsets.get(partition);

            Long committed = offset == null
                    ? null
                    : offset.offset();

            long endOffset = finales.get(partition).offset();

            Long lag = committed == null
                    ? null
                    : Math.max(0L, endOffset - committed);

            if (lag != null) {
                totalLag += lag;
            } else {
                particionesSinOffset++;
            }

            resultados.add(
                    new PartitionLag(
                            partition.topic(),
                            partition.partition(),
                            committed,
                            endOffset,
                            lag
                    )
            );
        }

        resultados.sort(
                Comparator.comparing(PartitionLag::topic)
                        .thenComparingInt(PartitionLag::partition)
        );

        return Map.of(
                "groupId", groupId,
                "state", grupo.state().toString(),
                "members", grupo.members().size(),
                "totalLag", totalLag,
                "partitionsWithoutOffset", particionesSinOffset,
                "partitions", resultados
        );
    }

    private void validarNombre(String nombre) {

        if (nombre == null
                || !nombre.matches("[a-zA-Z0-9._-]{1,249}")
                || nombre.equals(".")
                || nombre.equals("..")
                || nombre.startsWith("__")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Nombre de topic invalido o reservado"
            );
        }
    }

    private <T> T esperar(KafkaFuture<T> future) {

        try {

            return future.get(20, TimeUnit.SECONDS);

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Operacion interrumpida",
                    exception
            );

        } catch (TimeoutException exception) {

            throw new ResponseStatusException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "Kafka no respondio a tiempo",
                    exception
            );

        } catch (ExecutionException exception) {

            Throwable causa = exception.getCause();

            HttpStatus status = HttpStatus.BAD_GATEWAY;

            if (causa instanceof TopicExistsException) {

                status = HttpStatus.CONFLICT;

            } else if (
                    causa instanceof UnknownTopicOrPartitionException
                    || causa instanceof GroupIdNotFoundException
            ) {

                status = HttpStatus.NOT_FOUND;

            } else if (
                    causa instanceof InvalidRequestException
                    || causa instanceof InvalidTopicException
                    || causa instanceof InvalidPartitionsException
                    || causa instanceof InvalidReplicationFactorException
                    || causa instanceof InvalidConfigurationException
            ) {

                status = HttpStatus.BAD_REQUEST;

            } else if (
                    causa instanceof
                            org.apache.kafka.common.errors.TimeoutException
            ) {

                status = HttpStatus.GATEWAY_TIMEOUT;
            }

            throw new ResponseStatusException(
                    status,
                    causa == null
                            ? "Error administrativo de Kafka"
                            : causa.getMessage(),
                    exception
            );
        }
    }
}
