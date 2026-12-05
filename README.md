# Earth

```bash
mvn package
java -Doutput=earth.obj -jar target/earth-1.0-SNAPSHOT.jar
java -Dseed=42 -Dformat=ply -Doutput=target/earth.ply -jar target/earth-1.0-SNAPSHOT.jar
```
