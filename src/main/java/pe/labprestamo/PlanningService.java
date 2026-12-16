package pe.labprestamo;

import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class PlanningService {
 private final JdbcTemplate db;
 private final LabService lab;
 private final WaitlistQueries waitlist;
 public PlanningService(JdbcTemplate db,LabService lab,WaitlistQueries waitlist){
  this.db=db;
  this.lab=lab;
  this.waitlist=waitlist;
 }
 private Map<String,Object> one(String sql,Object... args){var rows=db.queryForList(sql,args);if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Registro no encontrado.");return rows.get(0);}
 private void conflict(String message){throw new ResponseStatusException(HttpStatus.CONFLICT,message);}
 private Map<String,Object> lockLoan(long id){
  var r=one("SELECT equipment_id FROM reservation WHERE id=?",id);
  one("SELECT id FROM equipment WHERE id=? FOR UPDATE",r.get("EQUIPMENT_ID"));
  return one("SELECT * FROM reservation WHERE id=? FOR UPDATE",id);
 }
 private void validateEnd(Map<String,Object> r,LocalDateTime end){
  var old=((Timestamp)r.get("ENDS_AT")).toLocalDateTime();
  if(!"PRESTADO".equals(r.get("STATUS")) || !old.isAfter(LocalDateTime.now()))conflict("Solo se renuevan préstamos activos que aún no vencieron.");
  if(end==null || !end.isAfter(old))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"El nuevo fin debe ser posterior al actual.");
  var e=one("SELECT state FROM equipment WHERE id=?",r.get("EQUIPMENT_ID"));
  if(!"OPERATIVO".equals(e.get("STATE")))conflict("El equipo requiere mantenimiento.");
  int count=db.queryForObject("SELECT COUNT(*) FROM reservation WHERE equipment_id=? AND id<>? AND status IN ('PENDIENTE','APROBADA','PRESTADO') AND starts_at<? AND ends_at>?",Integer.class,r.get("EQUIPMENT_ID"),r.get("ID"),end,old);
  if(count>0)conflict("La ampliación afecta otra reserva.");
 }
 @Transactional public void request(long id,String username,LocalDateTime end){
  var r=lockLoan(id);
  if(!username.equals(r.get("USERNAME")))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Solo puedes renovar tus préstamos.");
  validateEnd(r,end);
  if(db.queryForObject("SELECT COUNT(*) FROM renewal_request WHERE reservation_id=? AND status='PENDIENTE'",Integer.class,id)>0)conflict("Ya existe una renovación pendiente.");
  db.update("INSERT INTO renewal_request(reservation_id,requested_end,status) VALUES (?,?,'PENDIENTE')",id,end);
 }
 @Transactional public void decide(long id,String username,boolean approve,String note){
  var initial=one("SELECT reservation_id FROM renewal_request WHERE id=?",id);
  var loan=lockLoan(((Number)initial.get("RESERVATION_ID")).longValue());
  var request=one("SELECT * FROM renewal_request WHERE id=? FOR UPDATE",id);
  if(!"PENDIENTE".equals(request.get("STATUS")))conflict("La renovación ya fue atendida.");
  note=LabService.required(note,500);
  if(approve){var end=((Timestamp)request.get("REQUESTED_END")).toLocalDateTime();validateEnd(loan,end);db.update("UPDATE reservation SET ends_at=? WHERE id=?",end,loan.get("ID"));}
  db.update("UPDATE renewal_request SET status=?,decided_by=?,decision_note=? WHERE id=?",approve?"APROBADA":"RECHAZADA",username,note,id);
 }
 public List<Map<String,Object>> renewals(String username){
  String sql="SELECT n.*,r.username,e.code,e.name AS equipment_name,r.ends_at FROM renewal_request n JOIN reservation r ON r.id=n.reservation_id JOIN equipment e ON e.id=r.equipment_id";
  return username==null?db.queryForList(sql+" ORDER BY n.id DESC"):db.queryForList(sql+" WHERE r.username=? ORDER BY n.id DESC",username);
 }
 public List<Map<String,Object>> calendar(LocalDate from){
  if(from==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Selecciona una fecha.");
  // Only occupancy is shared: no student identities or reservation reasons.
  return db.queryForList("SELECT e.id AS equipment_id,e.code,e.name,r.starts_at,r.ends_at,r.status FROM reservation r JOIN equipment e ON e.id=r.equipment_id WHERE r.status IN ('PENDIENTE','APROBADA','PRESTADO') AND r.starts_at<? AND r.ends_at>? ORDER BY r.starts_at",from.plusDays(7).atStartOfDay(),from.atStartOfDay());
 }
 public List<Map<String,Object>> alerts(String username){
  var result=new ArrayList<Map<String,Object>>();
  for(var r:lab.reservations(username)){
   String status=(String)r.get("STATUS"),message=null;
   if(status.equals("APROBADA")||status.equals("RECHAZADA"))message="Reserva #"+r.get("ID")+": "+status;
   if(status.equals("PRESTADO")){var end=((Timestamp)r.get("ENDS_AT")).toLocalDateTime();if(end.isBefore(LocalDateTime.now()))message="Préstamo vencido: "+r.get("EQUIPMENT_NAME");else if(end.isBefore(LocalDateTime.now().plusHours(24)))message="Devuelve "+r.get("EQUIPMENT_NAME")+" antes de "+end;}
   if(message!=null)result.add(Map.of("message",message,"kind",status));
  }
  for(var n:renewals(username))result.add(Map.of("message","Renovación #"+n.get("ID")+": "+n.get("STATUS"),"kind","RENOVACION"));
  for(var t:db.queryForList("SELECT id,title FROM maintenance_ticket WHERE reported_by=? AND status='RESUELTO'",username))result.add(Map.of("message","Incidencia resuelta: "+t.get("TITLE"),"kind","MANTENIMIENTO"));
  result.addAll(waitlist.unread(username));
  return result;
 }
 @Transactional public void saveEquipment(Long id,String code,String name,String category,String state,String location,String serial){
  location=location==null?"":location.trim();serial=serial==null?"":serial.trim();
  if(location.length()>120||serial.length()>100)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Ubicación o serie demasiado larga.");
  if(id!=null&&"OPERATIVO".equals(state)&&db.queryForObject("SELECT COUNT(*) FROM maintenance_ticket WHERE equipment_id=? AND status<>'RESUELTO'",Integer.class,id)>0)conflict("Resuelve las incidencias antes de habilitar el equipo.");
  lab.saveEquipment(id,code,name,category,state);
  db.update("UPDATE equipment SET location=?,serial_number=? WHERE code=?",location,serial,code.trim());
 }
 public Map<String,Object> history(long id){
  var equipment=one("SELECT * FROM equipment WHERE id=?",id);
  return Map.of("equipment",equipment,"loans",db.queryForList("SELECT r.*,u.name AS student_name FROM reservation r JOIN app_user u ON u.username=r.username WHERE equipment_id=? ORDER BY r.id DESC",id),"incidents",db.queryForList("SELECT * FROM maintenance_ticket WHERE equipment_id=? ORDER BY id DESC",id));
 }
}
