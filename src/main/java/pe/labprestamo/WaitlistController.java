package pe.labprestamo;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class WaitlistController {
    private final WaitlistService service;
    private final WaitlistQueries queries;

    public WaitlistController(WaitlistService service, WaitlistQueries queries) {
        this.service=service;
        this.queries=queries;
    }

    public record Request(Long equipment_id, LocalDateTime starts_at, LocalDateTime ends_at) {}

    @PostMapping("/waitlist/entries")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> enlist(@RequestBody Request input, Authentication actor) {
        if (input.equipment_id()==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Indica el equipo");
        long id=service.enlist(actor.getName(),input.equipment_id(),input.starts_at(),input.ends_at());
        return Map.of("id",id,"status","ACTIVA");
    }

    // JDBC uses uppercase keys and SQL timestamps. Preserve null positions and local times.
    static Map<String,Object> fields(Map<String,Object> row) {
        Map<String,Object> result=new LinkedHashMap<>();
        row.forEach((key,value)->result.put(key.toLowerCase(Locale.ROOT),
            value instanceof Timestamp date ? date.toLocalDateTime() : value));
        return result;
    }

    @GetMapping("/waitlist/entries")
    public List<Map<String,Object>> history(Authentication actor) {
        return queries.history(actor.getName()).stream().map(WaitlistController::fields).toList();
    }

    @PostMapping("/waitlist/entries/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable long id, Authentication actor) {
        service.cancelByStudent(id,actor.getName());
    }

    @PostMapping("/waitlist/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@PathVariable long id, Authentication actor) {
        service.markRead(id,actor.getName());
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<?> business(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message",ex.getReason()));
    }

    @GetMapping("/admin/waitlist/entries")
    public List<Map<String,Object>> all() {
        return queries.all().stream().map(WaitlistController::fields).toList();
    }

    @PostMapping("/admin/waitlist/entries/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelAsAdmin(@PathVariable long id, Authentication actor) {
        service.cancelByAdmin(id,actor.getName());
    }

    @PostMapping("/admin/waitlist/entries/{id}/convert")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> convert(@PathVariable long id, Authentication actor) {
        long reservation=service.convert(id,actor.getName());
        return Map.of("id",id,"status","CONVERTIDA","reservation_id",reservation);
    }
}
