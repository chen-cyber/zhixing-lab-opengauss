#!/usr/bin/env bash
set -Eeuo pipefail
# Escape XML special characters before writing server-only credentials.
pass=${JSP_DEMO_PASSWORD:?Set JSP_DEMO_PASSWORD}
pass=${pass//&/\&amp;};pass=${pass//</\&lt;};pass=${pass//>/\&gt;};pass=${pass//\"/\&quot;};pass=${pass//\'/\&apos;}
printf '<tomcat-users><role rolename="teacher"/><user username="teacher" password="%s" roles="teacher"/></tomcat-users>\n' "$pass" > /usr/local/tomcat/conf/tomcat-users.xml
unset pass
exec catalina.sh run
