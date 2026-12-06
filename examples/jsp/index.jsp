<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" import="java.sql.*" %>
<%!
String esc(String value) {return value==null?"":value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
%>
<!doctype html><html lang="zh-CN"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>知行 Lab · JSP 教学示例</title><style>body{font-family:system-ui,"Microsoft YaHei",sans-serif;max-width:980px;margin:48px auto;padding:0 22px;background:#f6f7fb;color:#34354b}h1{font-size:26px}p{color:#83889c;line-height:1.9}form{margin:24px 0}input,button{font:inherit;padding:10px 14px;border:1px solid #ded9f0;border-radius:6px}button{background:#7562cd;color:white}table{width:100%;border-collapse:collapse;background:white}th,td{text-align:left;padding:14px;border-bottom:1px solid #ececf5}th{background:#efeafa}.note{padding:18px;background:#eee9fc;border-radius:8px}</style></head><body>
<h1>服务端动态页面：JSP + JDBC</h1>
<p>本页运行在独立的 Tomcat Servlet 容器中。JSP 先在服务端编译为 Servlet，再通过 JDBC 查询数据库并生成 HTML。</p>
<form method="get"><label>资源名称 <input name="q" maxlength="100" value="<%= esc(request.getParameter("q")) %>"></label> <button type="submit">查询资源</button></form>
<table><thead><tr><th>编号</th><th>资源名称</th><th>位置</th><th>容量</th></tr></thead><tbody>
<%
String query=request.getParameter("q");if(query==null)query="";if(query.length()>100)query=query.substring(0,100);
try {
 Class.forName("org.opengauss.Driver");
 try(Connection connection=DriverManager.getConnection(System.getenv("DB_URL"),System.getenv("DB_USER"),System.getenv("DB_PASSWORD"))) {
  connection.setReadOnly(true);
  try(PreparedStatement stmt=connection.prepareStatement("SELECT code,name,location,capacity FROM resource WHERE POSITION(LOWER(?) IN LOWER(name))>0 ORDER BY id")) {
   stmt.setString(1,query);
   try(ResultSet rs=stmt.executeQuery()) {while(rs.next()) {
%><tr><td><%=esc(rs.getString(1))%></td><td><%=esc(rs.getString(2))%></td><td><%=esc(rs.getString(3))%></td><td><%=rs.getInt(4)%></td></tr><%
   }}
  }
 }
}catch(Exception exception){response.setStatus(503);%><tr><td colspan="4">数据库尚未就绪，请确认主应用已成功启动。</td></tr><%}
%>
</tbody></table><p class="note">教学对比：此页面在服务端生成 HTML；主系统通过 React 与 JSON API 展示相同数据库中的资源。输入使用参数绑定，输出使用 HTML 转义。</p></body></html>
