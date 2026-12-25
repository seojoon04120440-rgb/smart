import com.smart_arsenal.client.anim.*;
import com.smart_arsenal.client.render.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;

/** 1인칭 자세와 동작 미리보기. 인자: 출력.png [idle|reload|link|other] */
public class PreviewHands {
	static BufferedImage sheet;
	static int n, cols = 4, w = 460, h = 259;

	static void shot(String label, GunPose p, RevolverDrawer.Look k) throws Exception {
		Raster r = new Raster(w, h, new Matrix4f().perspective((float) Math.toRadians(70), w / (float) h, 0.02f, 50), 0x7FA6C8);
		GunHands.draw(r, new Matrix4f(), p, k, 0, false, true, 1);
		Graphics2D g = (Graphics2D) sheet.getGraphics();
		g.drawImage(r.image(), n % cols * w, n / cols * h, null);
		g.setColor(Color.WHITE);
		g.drawString(label, n % cols * w + 6, n / cols * h + 14);
		g.drawLine(n % cols * w + w / 2 - 5, n / cols * h + h / 2, n % cols * w + w / 2 + 5, n / cols * h + h / 2);
		g.drawLine(n % cols * w + w / 2, n / cols * h + h / 2 - 5, n % cols * w + w / 2, n / cols * h + h / 2 + 5);
		n++;
	}

	static RevolverDrawer.Look look(GunPose p, float t, boolean reload) {
		RevolverDrawer.Look k = new RevolverDrawer.Look();
		k.crane = p.get(GunPose.CRANE);
		k.eject = p.get(GunPose.EJECT);
		k.spin = p.get(GunPose.SPIN);
		k.trigger = p.get(GunPose.TRIGGER);
		k.core = 0x62B4FF;
		k.coreType = 1;
		if (reload) {
			k.ammo = t < GunMotions.INSERTED ? 0 : 6;
			k.rounds = t < GunMotions.EJECTED ? 1 : t < GunMotions.INSERTED ? 0 : 2;
			k.loader = -1;
			if (t >= GunMotions.INSERTED && t < 0.7f) k.loader = 0;
			if (t >= GunMotions.INSERTED) k.loader = t < 0.68f ? 0 : -2;
		}
		return k;
	}

	static void motion(String name, GunMotion m, boolean reload, float... at) throws Exception {
		for (float t : at) {
			GunPose p = m.hands(t);
			if (reload && t >= GunMotions.INSERTED && t < 0.68f) p.set(GunPose.HOLD, 0);
			shot(name + " " + t, p, look(p, t, reload));
		}
	}

	public static void main(String[] a) throws Exception {
		String what = a.length > 1 ? a[1] : "idle";
		sheet = new BufferedImage(cols * w, 4 * h, BufferedImage.TYPE_INT_RGB);
		switch (what) {
			case "idle" -> {
				shot("idle", GunPose.hands(), look(GunPose.hands(), 0, false));
				GunPose s = GunPose.aim().set(GunPose.ATTACH, 1).set(GunPose.CUP, 1);
				shot("aim solo", s, look(s, 0, false));
				GunPose l = GunPose.aim().set(GunPose.ATTACH, 1).set(GunPose.CUP, 1).add(GunPose.GPITCH, 6);
				shot("aim linked", l, look(l, 0, false));
				GunPose k = GunPose.aim().set(GunPose.LEFT_OUT, 1).add(GunPose.GPITCH, 22).add(GunPose.GZ, 0.06f).add(GunPose.GY, 0.03f).set(GunPose.TRIGGER, 1);
				shot("kick", k, look(k, 0, false));
				motion("draw", GunMotions.DRAW, false, 0.1f, 0.3f, 0.5f, 0.7f);
				motion("tap", GunMotions.TAP, false, 0.1f, 0.42f);
				motion("throw", GunMotions.THROW, false, 0.2f, 0.36f);
				motion("flourish", GunMotions.FLOURISH, false, 0.2f, 0.35f, 0.5f, 0.75f);
			}
			case "reload" -> motion("reload", GunMotions.RELOAD, true, 0.05f, 0.1f, 0.2f, 0.27f, 0.3f, 0.36f, 0.42f, 0.48f, 0.53f, 0.59f, 0.62f, 0.68f, 0.74f, 0.79f, 0.83f, 0.9f);
			default -> {
				motion("link", GunMotions.LINK, false, 0.05f, 0.16f, 0.27f, 0.34f, 0.38f, 0.5f, 0.66f, 0.8f);
				motion("core", GunMotions.CORE_SWAP, false, 0.1f, 0.2f, 0.42f, 0.54f, 0.8f);
				motion("surge", GunMotions.SURGE, false, 0.2f, 0.5f, 0.8f);
			}
		}
		ImageIO.write(sheet, "png", new File(a[0]));
	}
}
