import com.smart_arsenal.client.render.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;

/** 렌즈, 코어, 비콘, 플레어, 리볼버 뒤 화면 미리보기. */
public class PreviewGear {
	static final int W = 450, H = 400;

	static Raster raster() throws Exception {
		return new Raster(W, H, new Matrix4f().perspective((float) Math.toRadians(30), W / (float) H, 0.05f, 200), 0x6F87A0);
	}

	static Matrix4f view(float d, float pitch, float yaw) {
		return new Matrix4f().translate(0, 0, -d).rotateX((float) Math.toRadians(pitch)).rotateY((float) Math.toRadians(yaw));
	}

	public static void main(String[] a) throws Exception {
		BufferedImage sheet = new BufferedImage(W * 4, H * 3, BufferedImage.TYPE_INT_RGB);
		int[] colors = {0, 0x62B4FF, 0xC46BFF, 0x7CFF6B, 0xFF5C5C, 0xE9F4FF};
		for (int i = 0; i < 12; i++) {
			Raster r = raster();
			if (i < 4) {
				int c = i == 2 ? 0xFF9E00 : 0x00F0FF;
				if (i == 0) {
					GearMesh.drawLens(r, view(4.6f, 14, 205), c, 1, 0, 0);
				} else if (i == 1) {
					GearMesh.drawLens(r, view(4.6f, 10, 180), c, 1, 0, 20);
				} else if (i == 2) {
					Matrix4f v = view(5.4f, 24, 200);
					GearMesh.drawCase(r, new Matrix4f(v).translate(0, -0.7f, 0), c, 1);
					GearMesh.drawLens(r, new Matrix4f(v).translate(0, 0.35f, 0).rotateX(-0.35f).scale(0.85f), c, 1, 0, 0);
				} else {
					GearMesh.drawLens(r, view(4.6f, 10, 285), c, 1, 0, 0);
				}
			} else if (i < 9) {
				GearMesh.drawCore(r, view(5.4f, 18, 210), i - 3, colors[i - 3], 1);
			} else if (i == 9) {
				GearMesh.drawBeacon(r, view(5.5f, 18, 30), 0x00F0FF, 1, 20, 1);
			} else if (i == 10) {
				GearMesh.drawFlare(r, view(5f, 18, 30), 0xFF9E00, 1);
			} else {
				RevolverDrawer.Look k = new RevolverDrawer.Look();
				k.ammo = 4;
				k.heat = 0.6f;
				k.locks = 2;
				RevolverDrawer.draw(r, view(4.2f, 26, -10).translate(0, -0.4f, 0f), k, true);
			}
			sheet.getGraphics().drawImage(r.image(), i % 4 * W, i / 4 * H, null);
		}
		ImageIO.write(sheet, "png", new File(a[0]));
	}
}
