package edu.ustb.lab;

import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SeedData implements ApplicationRunner {
    private final Db db;private final PasswordEncoder encoder;private final Clock clock;
    @Value("${app.seed}") boolean seed;
    @Value("${app.admin-password}") String adminPassword;
    @Value("${app.demo-password}") String demoPassword;
    public SeedData(Db db,PasswordEncoder encoder,Clock clock) {this.db=db;this.encoder=encoder;this.clock=clock;}
    @Override @Transactional public void run(ApplicationArguments args) throws Exception {
        // The entire schema and first-run data commit together. Subsequent starts preserve records.
        db.jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {ScriptUtils.executeSqlScript(connection,new ClassPathResource("schema.sql"));return null;});
        if(db.count("SELECT COUNT(*) FROM app_user")==0) {
            if(adminPassword.length()<12 || demoPassword.length()<12) throw new IllegalArgumentException("Initial account passwords must contain at least 12 characters");
            String hash=encoder.encode(demoPassword);
            db.jdbc.update("INSERT INTO app_user(username,password_hash,display_name,role,department) VALUES(?,?,?,?,?)","admin",encoder.encode(adminPassword),"李老师","ADMIN","实验教学中心");
            db.jdbc.update("INSERT INTO app_user(username,password_hash,display_name,role,department) VALUES(?,?,?,?,?)","student",hash,"陈同学","STUDENT","计算机与通信工程学院");
            db.jdbc.update("INSERT INTO app_user(username,password_hash,display_name,role,department) VALUES(?,?,?,?,?)","teacher",hash,"王老师","TEACHER","计算机与通信工程学院");
        }
        if(!seed || db.count("SELECT COUNT(*) FROM resource")>0) return;
        String[][] resources={
            {"LAB-301","计算机综合实验室","LAB","计算机","信息楼 A301","36","ACTIVE","为课程实验与团队项目提供独立、安静的协作空间，支持数据库、程序设计及软件工程实践。","高性能工作站,双屏显示器,投影设备,千兆网络"},
            {"LAB-302","人工智能创新工坊","LAB","人工智能","信息楼 A302","20","ACTIVE","配备 GPU 工作站，面向机器学习、计算机视觉和智能系统的探索与验证。","GPU 工作站,Python 环境,智能小车,协作白板"},
            {"LAB-405","嵌入式与物联网实验室","LAB","电子工程","信息楼 B405","24","ACTIVE","从传感器到边缘设备，完成嵌入式开发、物联网连接与软硬件联合调试。","STM32 套件,逻辑分析仪,焊接工位,传感器"},
            {"LAB-203","数字媒体创作空间","LAB","数字媒体","创新楼 C203","16","ACTIVE","支持数字影像处理、交互设计与可视化作品创作的开放式空间。","图形工作站,数位板,校色显示器,录音设备"},
            {"LAB-501","网络安全实验室","LAB","计算机","信息楼 A501","30","ACTIVE","独立网络沙箱，为网络协议、安全攻防和分布式系统课程提供实验条件。","隔离网络,网络交换机,Linux 环境,服务器集群"},
            {"LAB-106","精密测量实验室","LAB","电子工程","实验楼 D106","12","MAINTENANCE","提供精密信号测量、电子电路测试和基础仪器操作训练，目前进行年度设备维护。","示波器,信号发生器,数字万用表,防静电工位"},
            {"EQ-001","数字示波器","EQUIPMENT","测量仪器","实验楼 D102","1","ACTIVE","RIGOL DS1054Z，四通道 50 MHz 数字示波器，适合电路测量与信号分析。","四通道,50 MHz,附探头,独立设备"},
            {"EQ-002","便携 GPU 工作站","EQUIPMENT","计算设备","信息楼 A302","1","ACTIVE","移动深度学习工作站，适合模型训练、三维渲染和现场计算任务。","RTX 显卡,64 GB 内存,CUDA,电源适配器"},
            {"EQ-003","STM32 开发套件","EQUIPMENT","开发套件","信息楼 B405","1","ACTIVE","完整的嵌入式开发工具包，包含开发板、调试器及常用传感器模块。","STM32F4,ST-Link,传感器包,USB 数据线"},
            {"EQ-004","数码微单相机","EQUIPMENT","影像设备","创新楼 C203","1","ACTIVE","用于科研影像采集、课程记录和数字媒体创作，含标准变焦镜头。","4K 录像,标准变焦镜头,存储卡,摄影包"},
            {"EQ-005","便携投影仪","EQUIPMENT","演示设备","创新楼 C201","1","ACTIVE","适用于小组答辩、课程展示和移动教学场景。","1080P,HDMI,便携包,遥控器"},
            {"EQ-006","逻辑分析仪","EQUIPMENT","测量仪器","信息楼 B405","1","MAINTENANCE","用于嵌入式总线协议分析和时序调试，当前校准中。","16 通道,协议解码,USB 连接,测试夹"}
        };
        for(var r:resources) db.jdbc.update("INSERT INTO resource(code,name,kind,category,location,capacity,status,description,features) VALUES(?,?,?,?,?,?,?,?,?)",r[0],r[1],r[2],r[3],r[4],Integer.parseInt(r[5]),r[6],r[7],r[8]);
        LocalDate today=LocalDate.now(clock);
        for(int d=-12;d<=7;d++) {
            if(today.plusDays(d).getDayOfWeek()==DayOfWeek.SUNDAY) continue;
            for(int j=0;j<2+(Math.floorMod(d,3));j++) {
                long resource=1+Math.floorMod(d+j,5);long user=2+(j%2);
                int hour=8+j*3;
                LocalDateTime start=today.plusDays(d).atTime(hour,0);
                String status=d<0?"APPROVED":(j%3==0?"PENDING":"APPROVED");
                db.jdbc.update("INSERT INTO reservation(resource_id,user_id,start_at,end_at,purpose,participants,status,idempotency_key) VALUES(?,?,?,?,?,?,?,?)",resource,user,start,start.plusHours(2),j%2==0?"数据库系统课程实验":"团队项目与创新实践",4+j*2,status,"seed-"+d+"-"+j);
            }
        }
        db.jdbc.update("INSERT INTO audit_log(actor_id,action,summary) VALUES(1,'INITIALIZE','初始化教学资源与演示预约')");
    }
}
