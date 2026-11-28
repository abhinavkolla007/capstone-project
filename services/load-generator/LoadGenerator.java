import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.concurrent.*;
/** Bounded local workload. args: seconds, concurrency; services resolved within Compose. */
public class LoadGenerator {
 public static void main(String[]args)throws Exception {
  int seconds=args.length>0?Integer.parseInt(args[0]):3600, concurrency=args.length>1?Integer.parseInt(args[1]):4;
  if(seconds<1||seconds>86400||concurrency<1||concurrency>32)throw new IllegalArgumentException("Use 1..86400 seconds and 1..32 workers");
  long end=System.nanoTime()+seconds*1_000_000_000L;var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
  try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
   for(int n=0;n<concurrency;n++)pool.submit(()->{while(System.nanoTime()<end){for(String name:new String[]{"user","order","payment"}){try{String route=name.equals("user")?"users":name+"s";var builder=HttpRequest.newBuilder(URI.create("http://"+name+"-service:8080/api/"+route)).timeout(Duration.ofSeconds(4));if(!name.equals("user"))builder.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(name.equals("order")?"{\"item\":\"book\",\"quantity\":1}":"{\"orderId\":\"demo\",\"amount\":25}"));client.send(builder.build(),HttpResponse.BodyHandlers.discarding());Thread.sleep(100);}catch(Exception e){try{Thread.sleep(500);}catch(InterruptedException ignored){Thread.currentThread().interrupt();return;}}}}});
  }
 }
}
