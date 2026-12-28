import com.google.zxing.*;
import com.google.zxing.common.*;
import com.google.zxing.qrcode.*;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import javax.imageio.ImageIO;

// Use a new, private directory for every cohort. Do not print or commit the codes.
class StudyCards {
    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !args[0].matches("[1-9][0-9]{4,19}")) throw new IllegalArgumentException();
        Path dir = Files.createDirectory(Path.of(args[1]));
        var rng = new SecureRandom();
        var hex = HexFormat.of();
        var digest = MessageDigest.getInstance("SHA-256");
        var hashes = new LinkedHashSet<String>();
        for (int i=1; i<=30; i++) {
            byte[] random = new byte[16];
            rng.nextBytes(random);
            String code = "PK14."+args[0]+"."+hex.formatHex(random);
            var matrix = new QRCodeWriter().encode(code, BarcodeFormat.QR_CODE, 600,600,
                Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.Q));
            var img = new BufferedImage(600,660,BufferedImage.TYPE_INT_RGB);
            var g = img.createGraphics();
            g.setColor(java.awt.Color.WHITE); g.fillRect(0,0,600,660);
            g.setColor(java.awt.Color.BLACK); g.setFont(new java.awt.Font("SansSerif",1,30));
            String label=String.format(Locale.ROOT,"P%03d",i);
            g.drawString("PocketKB   "+label,170,627); g.dispose();
            for(int y=0;y<600;y++)for(int x=0;x<600;x++) img.setRGB(x,y,matrix.get(x,y)?0:0xffffff);
            var file=dir.resolve(label+".png").toFile();
            ImageIO.write(img,"png",file);
            int[] pixels=ImageIO.read(file).getRGB(0,0,600,660,null,0,600);
            String decoded=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(
                new RGBLuminanceSource(600,660,pixels)))).getText();
            if(!decoded.equals(code)||!hashes.add(hex.formatHex(digest.digest(code.getBytes(java.nio.charset.StandardCharsets.US_ASCII)))))
                throw new IllegalStateException("Card verification failed");
        }
        Files.writeString(dir.resolve("hashes.txt"),String.join(".",hashes));
        System.out.println("Verified 30 distinct cards");
    }
}
