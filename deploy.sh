#!/bin/bash

set -e

SERVER="appadmin@smallapp-server.tailb45b46.ts.net"
DEPLOY_DIR="/var/www/be"
JAR_FILE="target/be.jar"


#echo "=== Build ==="
#./mvnw clean package -DskipTests
#
#
#echo "=== Upload jar ==="
#
#cat $JAR_FILE | ssh $SERVER "cat > $DEPLOY_DIR/be.jar"
#
#
#echo "=== Upload env ==="
#
#scp .env $SERVER:$DEPLOY_DIR/.env


echo "=== Restart backend ==="

ssh $SERVER <<EOF

cd $DEPLOY_DIR

PID=\$(sudo lsof -t -i:8080)

if [ -n "\$PID" ]; then
    echo "Stopping old app PID=\$PID"
    sudo kill -9 \$PID
fi

echo "Starting app..."

nohup java -jar be.jar > app.log 2>&1 &

echo "Backend started"

EOF


echo "=== Deploy Done ==="