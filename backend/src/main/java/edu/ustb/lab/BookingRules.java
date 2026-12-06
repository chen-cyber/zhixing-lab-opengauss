package edu.ustb.lab;

import java.time.*;

public final class BookingRules {
    private BookingRules() {}
    public static void validate(LocalDateTime start,LocalDateTime end,Clock clock) {
        LocalDateTime now=LocalDateTime.now(clock);
        if(start==null || end==null) throw new ApiError(400,"请选择完整的预约时间");
        if(!start.isAfter(now)) throw new ApiError(400,"预约开始时间必须晚于当前时间");
        if(start.toLocalDate().isAfter(now.toLocalDate().plusDays(30))) throw new ApiError(400,"最多可提前 30 天预约");
        long minutes=Duration.between(start,end).toMinutes();
        if(minutes<30 || minutes>240) throw new ApiError(400,"每次预约时长为 30 分钟至 4 小时");
        if(!start.toLocalDate().equals(end.toLocalDate()) || start.getHour()<8 || end.toLocalTime().isAfter(LocalTime.of(22,0))) throw new ApiError(400,"开放时间为每天 08:00—22:00，不支持跨日预约");
        if(start.getMinute()%30!=0 || end.getMinute()%30!=0 || start.getSecond()!=0 || end.getSecond()!=0 || start.getNano()!=0 || end.getNano()!=0) throw new ApiError(400,"请选择整点或半点时间");
    }
}
