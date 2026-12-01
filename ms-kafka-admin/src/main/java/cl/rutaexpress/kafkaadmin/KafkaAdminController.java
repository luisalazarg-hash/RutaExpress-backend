
package cl.rutaexpress.kafkaadmin;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/kafka")
public class KafkaAdminController {

    private final KafkaAdminService service;

    public KafkaAdminController(KafkaAdminService service) {
        this.service = service;
    }

    public record CrearTopicRequest(
            String name,
            int partitions,
            int replicationFactor
    ) {}

    public record ModificarParticionesRequest(
            int partitions
    ) {}

    @GetMapping("/status")
    public Map<String, Object> status() {

        return Map.of(
                "service", "kafka-admin",
                "topics", service.listarTopics()
        );
    }

    @GetMapping("/topics")
    public Set<String> listarTopics() {
        return service.listarTopics();
    }

    @GetMapping("/topics/{topic}")
    public Map<String, Object> consultarTopic(
            @PathVariable String topic
    ) {
        return service.consultarTopic(topic);
    }

    @PostMapping("/topics")
    @ResponseStatus(HttpStatus.CREATED)
    public void crearTopic(
            @RequestBody CrearTopicRequest request
    ) {

        service.crearTopic(
                request.name(),
                request.partitions(),
                request.replicationFactor()
        );
    }

    @PatchMapping("/topics/{topic}/partitions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void modificarParticiones(
            @PathVariable String topic,
            @RequestBody ModificarParticionesRequest request
    ) {

        service.modificarParticiones(
                topic,
                request.partitions()
        );
    }

    @DeleteMapping("/topics/{topic}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarTopic(
            @PathVariable String topic
    ) {
        service.eliminarTopic(topic);
    }

    @GetMapping("/topics/{topic}/config")
    public Map<String, String> consultarConfiguracion(
            @PathVariable String topic
    ) {
        return service.consultarConfiguracion(topic);
    }

    @PatchMapping("/topics/{topic}/config")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void modificarConfiguracion(
            @PathVariable String topic,
            @RequestBody Map<String, String> cambios
    ) {
        service.modificarConfiguracion(topic, cambios);
    }

    @GetMapping("/brokers")
    public Map<String, Object> consultarBrokers() {
        return service.consultarBrokers();
    }

    @GetMapping("/groups")
    public List<String> listarConsumerGroups() {
        return service.listarConsumerGroups();
    }

    @GetMapping("/groups/{groupId}/lag")
    public Map<String, Object> consultarLag(
            @PathVariable String groupId
    ) {
        return service.consultarLag(groupId);
    }
}
