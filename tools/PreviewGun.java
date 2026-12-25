import com.smart_arsenal.client.render.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;

/** 리볼버 모델 미리보기. */
public class PreviewGun {
	public static void main(String[] a) throws Exception {
		int w = 900, h = 560;
		BufferedImage sheet = new BufferedImage(w * 2, h * 2, BufferedImage.TYPE_INT_RGB);
		float[][] views = {{12, 62, 0}, {4, -90, 0}, {22, -128, 0}, {16, 20, 1}};
		for (int i = 0; i < 4; i++) {
			Raster r = new Raster(w, h, new Matrix4f().perspective((float) Math.toRadians(30), w / (float) h, 0.1f, 100), 0x6F87A0);
			RevolverDrawer.Look k = new RevolverDrawer.Look();
			k.ammo = i == 2 ? 4 : 6;
			k.heat = i == 1 ? 0.3f : 0;
			if (i == 1) k.theme = 0xFF9E00;
			if (i == 2) k.theme = 0xB5179E;
			k.crane = views[i][2];
			k.locks = 3;
			for (int q = 0; q < 4; q++) k.parts[q] = i == 0 ? 1 : i == 2 ? 2 : 0;
			k.core = i == 3 ? 0x62B4FF : i == 1 ? 0xFF9E00 : 0x00F0FF;
			if (i == 3) { k.loader = 0.9f; k.rounds = 0; }
			Matrix4f m = new Matrix4f().translate(0, 0.1f, -11.5f).rotateX((float) Math.toRadians(views[i][0])).rotateY((float) Math.toRadians(views[i][1])).translate(0, 0.75f, 1.6f);
			RevolverDrawer.draw(r, m, k, true);
			sheet.getGraphics().drawImage(r.image(), i % 2 * w, i / 2 * h, null);
			if (i == 0) System.out.println("quads " + r.quads);
		}
		ImageIO.write(sheet, "png", new File(a[0]));
	}
}
