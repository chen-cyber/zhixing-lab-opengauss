package edu.ustb.lab;

import java.time.*;
import java.util.*;
import com.github.benmanes.caffeine.cache.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LabService {
    private final Db db;private final Clock clock;
    private final Cache<String,List<Map<String,Object>>> catalog=Caffeine.newBuilder().maximumSize(1).expireAfterWrite(java.time.Duration.ofSeconds(60)).build();
    public LabService(Db db,Clock clock) {this.db=db;this.clock=clock;}
    public List<Map<String,Object>> resources(String kind,String q,String category) {
        var all=catalog.get("all",key->db.rows("SELECT * FROM resource ORDER BY id"));
        String search=q==null?"":q.trim().toLowerCase(Locale.ROOT);
        return all.stream().filter(r -> kind==null || kind.isBlank() || kind.equals(r.get("kind")))
            .filter(r -> category==null || category.isBlank() || category.equals(r.get("category")))
            .filter(r -> search.isEmpty() || (r.get("name")+" "+r.get("code")+" "+r.get("location")).toLowerCase(Locale.ROOT).contains(search)).toList();
    }
    public List<Map<String,Object>> schedule(long resource,LocalDate day,long viewer,boolean admin) {
        return db.rows("SELECT id,start_at,end_at,status,user_id FROM reservation WHERE resource_id=? AND start_at>=? AND start_at<? AND status IN ('PENDING','APPROVED','BORROWED') ORDER BY start_at",resource,day.atStartOfDay(),day.plusDays(1).atStartOfDay()).stream().map(r->{
            boolean mine=((Number)r.remove("userId")).longValue()==viewer;
            r.put("mine",mine);return r;
        }).toList();
    }
    private Map<String,Object> reservation(long id) {
        return db.one("SELECT b.*,r.name resource_name,r.code resource_code,r.location,r.kind,r.category,u.display_name,u.department FROM reservation b JOIN resource r ON b.resource_id=r.id JOIN app_user u ON b.user_id=u.id WHERE b.id=?",id);
    }
    @Transactional public Map<String,Object> create(long user,boolean admin,ApiController.Booking input) {
        BookingRules.validate(input.startAt(),input.endAt(),clock);
        var resource=db.one("SELECT * FROM resource WHERE id=? FOR UPDATE",input.resourceId());
        var previous=db.rows("SELECT id,resource_id,start_at,end_at,purpose,participants FROM reservation WHERE user_id=? AND idempotency_key=?",user,input.idempotencyKey());
        if(!previous.isEmpty()) {
            var p=previous.get(0);
            if(((Number)p.get("resourceId")).longValue()!=input.resourceId() || !LocalDateTime.parse((String)p.get("startAt")).equals(input.startAt()) || !LocalDateTime.parse((String)p.get("endAt")).equals(input.endAt()) || !p.get("purpose").equals(input.purpose().trim()) || ((Number)p.get("participants")).intValue()!=input.participants()) throw new ApiError(409,"重复请求的内容不一致，请重新提交");
            return reservation(((Number)p.get("id")).longValue());
        }
        if(!"ACTIVE".equals(resource.get("status"))) throw new ApiError(409,"该资源正在维护，暂不接受预约");
        if(input.participants()>((Number)resource.get("capacity")).intValue()) throw new ApiError(400,"使用人数超过资源容量");
        // Serialize every mutation for a resource on this row lock, then recheck overlap.
        if(db.count("SELECT COUNT(*) FROM reservation WHERE resource_id=? AND status IN ('PENDING','APPROVED','BORROWED') AND start_at<? AND end_at>?",input.resourceId(),input.endAt(),input.startAt())>0) throw new ApiError(409,"所选时段已被预约，请选择其他时间");
        long id=db.insert("INSERT INTO reservation(resource_id,user_id,start_at,end_at,purpose,participants,status,idempotency_key) VALUES(?,?,?,?,?,?,?,?)",input.resourceId(),user,input.startAt(),input.endAt(),input.purpose().trim(),input.participants(),admin?"APPROVED":"PENDING",input.idempotencyKey());
        db.audit(user,"RESERVE",id,"预约 "+resource.get("name"));return reservation(id);
    }
    public Map<String,Object> reservations(long user,boolean admin,String scope,String status,int page,int size) {
        if(!"mine".equals(scope) && !admin) throw new ApiError(403,"仅管理员可查看其他人的申请");
        var args=new ArrayList<Object>();String where=" WHERE 1=1";
        if("mine".equals(scope)) {where+=" AND b.user_id=?";args.add(user);}
        if("pending".equals(scope)) {where+=" AND b.status='PENDING'";}
        if(status!=null && !status.isBlank()) {where+=" AND b.status=?";args.add(status);}
        long total=db.count("SELECT COUNT(*) FROM reservation b"+where,args.toArray());
        var queryArgs=new ArrayList<>(args);queryArgs.add(size);queryArgs.add((page-1)*size);
        var rows=db.rows("SELECT b.*,r.name resource_name,r.code resource_code,r.location,r.kind,u.display_name,u.department FROM reservation b JOIN resource r ON b.resource_id=r.id JOIN app_user u ON b.user_id=u.id"+where+" ORDER BY b.created_at DESC,b.id DESC LIMIT ? OFFSET ?",queryArgs.toArray());
        return Map.of("items",rows,"total",total,"page",page,"pageSize",size);
    }
    @Transactional public Map<String,Object> action(long id,long actor,boolean admin,String action,String note) {
        var initial=db.one("SELECT resource_id FROM reservation WHERE id=?",id);
        db.one("SELECT id FROM resource WHERE id=? FOR UPDATE",initial.get("resourceId"));
        var r=db.one("SELECT * FROM reservation WHERE id=? FOR UPDATE",id);
        boolean owner=((Number)r.get("userId")).longValue()==actor;
        String state=(String)r.get("status");String next;
        switch(action) {
            case "APPROVE","REJECT" -> {
                if(!admin) throw new ApiError(403,"仅管理员可审批申请");
                if(!"PENDING".equals(state)) throw new ApiError(409,"申请状态已变化，请刷新后重试");
                if("REJECT".equals(action) && (note==null || note.isBlank())) throw new ApiError(400,"请填写驳回原因");
                if("APPROVE".equals(action) && !LocalDateTime.parse((String)r.get("endAt")).isAfter(LocalDateTime.now(clock))) throw new ApiError(409,"预约时段已结束，不能再批准");
                next="APPROVE".equals(action)?"APPROVED":"REJECTED";
            }
            case "CANCEL" -> {
                if(!owner && !admin) throw new ApiError(403,"不能取消他人的预约");
                if(!Set.of("PENDING","APPROVED").contains(state)) throw new ApiError(409,"当前状态不能取消");
                if(!LocalDateTime.parse((String)r.get("endAt")).isAfter(LocalDateTime.now(clock))) throw new ApiError(409,"已结束的预约不能取消");
                next="CANCELLED";
            }
            case "BORROW","RETURN" -> {
                if(!owner && !admin) throw new ApiError(403,"不能操作他人的借用记录");
                if(!"EQUIPMENT".equals(db.one("SELECT kind FROM resource WHERE id=?",r.get("resourceId")).get("kind"))) throw new ApiError(400,"仅设备支持领用与归还");
                if("BORROW".equals(action)) {
                    if(!"APPROVED".equals(state)) throw new ApiError(409,"申请获批后才可领用");
                    if(db.count("SELECT COUNT(*) FROM reservation WHERE resource_id=? AND id<>? AND status='BORROWED'",r.get("resourceId"),id)>0) throw new ApiError(409,"该设备尚未归还，请联系管理员");
                    var now=LocalDateTime.now(clock);var start=LocalDateTime.parse((String)r.get("startAt"));var end=LocalDateTime.parse((String)r.get("endAt"));
                    if(now.isBefore(start.minusMinutes(30)) || !now.isBefore(end)) throw new ApiError(409,"请在预约开始前 30 分钟至结束前领用");
                    next="BORROWED";
                } else {if(!"BORROWED".equals(state)) throw new ApiError(409,"该设备尚未领用或已经归还");next="RETURNED";}
            }
            default -> throw new ApiError(400,"不支持的操作");
        }
        db.jdbc.update("UPDATE reservation SET status=?,review_note=?,updated_at=CURRENT_TIMESTAMP WHERE id=?",next,note,id);
        db.audit(actor,action,id,"预约 #"+id+"："+state+" → "+next);return reservation(id);
    }
    @Transactional public Map<String,Object> saveResource(Long id,long actor,ApiController.ResourceInput in) {
        if("EQUIPMENT".equals(in.kind()) && in.capacity()!=1) throw new ApiError(400,"每个设备编号对应一台设备，容量应为 1");
        if(id==null) {
            id=db.insert("INSERT INTO resource(code,name,kind,category,location,capacity,status,description,features) VALUES(?,?,?,?,?,?,?,?,?)",in.code().trim(),in.name().trim(),in.kind(),in.category().trim(),in.location().trim(),in.capacity(),in.status(),in.description().trim(),in.features().trim());
        } else {
            var existing=db.one("SELECT * FROM resource WHERE id=? FOR UPDATE",id);
            if(!in.kind().equals(existing.get("kind"))) throw new ApiError(400,"创建后不能修改资源类型");
            if(db.count("SELECT COUNT(*) FROM reservation WHERE resource_id=? AND status IN ('PENDING','APPROVED','BORROWED') AND end_at>? AND (participants>? OR ?='MAINTENANCE')",id,LocalDateTime.now(clock),in.capacity(),in.status())>0) throw new ApiError(409,"已有有效预约，请先处理预约后再维护或缩减容量");
            db.jdbc.update("UPDATE resource SET code=?,name=?,category=?,location=?,capacity=?,status=?,description=?,features=? WHERE id=?",in.code().trim(),in.name().trim(),in.category().trim(),in.location().trim(),in.capacity(),in.status(),in.description().trim(),in.features().trim(),id);
        }
        db.audit(actor,"RESOURCE_UPDATE",id,"保存资源 "+in.name());
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization() {
            @Override public void afterCommit() {catalog.invalidateAll();}
        });
        return db.one("SELECT * FROM resource WHERE id=?",id);
    }
    public Map<String,Object> dashboard(long user,boolean admin) {
        LocalDate today=LocalDate.now(clock);LocalDateTime now=LocalDateTime.now(clock);
        var stats=new LinkedHashMap<String,Object>();
        for(String kind:List.of("LAB","EQUIPMENT")) stats.put(kind.equals("LAB")?"availableLabs":"availableEquipment",db.count("SELECT COUNT(*) FROM resource r WHERE kind=? AND status='ACTIVE' AND NOT EXISTS(SELECT 1 FROM reservation b WHERE b.resource_id=r.id AND b.status IN ('PENDING','APPROVED','BORROWED') AND b.start_at<=? AND b.end_at>?)",kind,now,now));
        stats.put("myUpcoming",db.count("SELECT COUNT(*) FROM reservation WHERE user_id=? AND status IN ('PENDING','APPROVED','BORROWED') AND end_at>?",user,now));
        stats.put("pending",admin?db.count("SELECT COUNT(*) FROM reservation WHERE status='PENDING' AND end_at>?",now):db.count("SELECT COUNT(*) FROM reservation WHERE user_id=? AND status='PENDING' AND end_at>?",user,now));
        var counts=db.rows("SELECT CAST(start_at AS DATE) reservation_day,COUNT(*) total FROM reservation WHERE start_at>=? AND start_at<? AND status NOT IN ('CANCELLED','REJECTED') GROUP BY CAST(start_at AS DATE)",today.minusDays(6).atStartOfDay(),today.plusDays(1).atStartOfDay());
        var trend=new ArrayList<Map<String,Object>>();
        for(int i=6;i>=0;i--) {String day=today.minusDays(i).toString();long n=counts.stream().filter(r->r.get("reservationDay").toString().equals(day)).mapToLong(r->((Number)r.get("total")).longValue()).sum();trend.add(Map.of("day",day,"total",n));}
        var upcoming=db.rows("SELECT b.*,r.name resource_name,r.kind,r.location FROM reservation b JOIN resource r ON r.id=b.resource_id WHERE user_id=? AND end_at>? AND b.status IN ('PENDING','APPROVED','BORROWED') ORDER BY start_at LIMIT 5",user,now);
        return Map.of("stats",stats,"trend",trend,"upcoming",upcoming,"today",today.toString(),"resourceCount",db.count("SELECT COUNT(*) FROM resource"));
    }
}
