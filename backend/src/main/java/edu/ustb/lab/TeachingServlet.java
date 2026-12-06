package edu.ustb.lab;

import java.io.IOException;
import javax.sql.DataSource;
import jakarta.servlet.http.*;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.*;

@Configuration
public class TeachingServlet {
    @Bean ServletRegistrationBean<HttpServlet> textbookServlet(DataSource source) {
        HttpServlet servlet=new HttpServlet() {
            @Override protected void doGet(HttpServletRequest request,HttpServletResponse response) throws IOException {
                response.setContentType("text/html;charset=UTF-8");
                var out=response.getWriter();out.print("<!doctype html><html lang='zh-CN'><meta charset='utf-8'><title>Servlet + JDBC 教学示例</title><body><h1>Servlet + JDBC 资源查询</h1><p>此页由 HttpServlet.doGet 在服务端生成，使用 PreparedStatement 访问真实数据库。</p><form method='get'><label>资源名称 <input name='q' maxlength='100'></label><button>查询</button></form><table border='1' cellpadding='10'><tr><th>编号</th><th>资源名称</th><th>位置</th></tr>");
                String q=request.getParameter("q");if(q==null) q="";if(q.length()>100) q=q.substring(0,100);
                try(var c=source.getConnection();var statement=c.prepareStatement("SELECT code,name,location FROM resource WHERE POSITION(LOWER(?) IN LOWER(name))>0 ORDER BY id")) {
                    statement.setString(1,q);
                    try(var rs=statement.executeQuery()) {while(rs.next()) out.print("<tr><td>"+escape(rs.getString(1))+"</td><td>"+escape(rs.getString(2))+"</td><td>"+escape(rs.getString(3))+"</td></tr>");}
                } catch(Exception e) {response.setStatus(503);out.print("<tr><td colspan='3'>数据库暂时不可用</td></tr>");}
                out.print("</table><p><a href='/'>返回系统</a></p></body></html>");
            }
        };
        return new ServletRegistrationBean<>(servlet,"/teaching/servlet");
    }
    static String escape(String s) {return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
}
