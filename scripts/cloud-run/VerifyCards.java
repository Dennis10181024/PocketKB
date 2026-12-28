import com.google.zxing.*;
import com.google.zxing.common.*;
import com.google.zxing.qrcode.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import javax.imageio.ImageIO;

// HEAD only. No images, identities or credentials are printed.
class VerifyCards {
    public static void main(String[] args) throws Exception {
        var http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
        var url = URI.create("https://pocketkb-images-1056938096983.asia-east1.run.app/opening-image");
        int valid=0;
        for(int i=0;i<=30;i++){
            String token="invalid-control";
            if(i>0){
                var img=ImageIO.read(Path.of(args[0],String.format(java.util.Locale.ROOT,"P%03d.png",i)).toFile());
                var source=new RGBLuminanceSource(600,660,img.getRGB(0,0,600,660,null,0,600));
                token=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source))).getText();
                if(!token.matches("PK14\\.1056938096983\\.[a-f0-9]{32}")) throw new IllegalArgumentException();
            }
            var r=http.send(HttpRequest.newBuilder(url).method("HEAD",HttpRequest.BodyPublishers.noBody())
              .timeout(Duration.ofSeconds(30)).header("X-Play-Code",token).header("X-Scenario","drill_fire_dorm").build(),
              HttpResponse.BodyHandlers.discarding());
            if(i==0) { if(r.statusCode()!=403)throw new IllegalStateException("Control "+r.statusCode()); }
            else if(r.statusCode()==204 && r.headers().firstValue("X-Photo-Remaining").orElse("").equals("1"))valid++;
            else System.out.println("Card "+i+" HTTP "+r.statusCode());
        }
        System.out.println("Ready: "+valid+"/30; invalid control rejected");
    }
}
