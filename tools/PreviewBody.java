import com.smart_arsenal.client.anim.*;
import com.smart_arsenal.client.render.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 3인칭 자세 미리보기. */
public class PreviewBody {
	static BufferedImage sheet;
	static int n, cols = 7, w = 270, h = 300;

	/** 스킨 상자. u v 는 스킨에서의 왼쪽 위. */
	static Mesh box(float x, float y, float z, float sx, float sy, float sz, int u, int v) {
		Mesh m = new Mesh();
		float X = x + sx, Y = y + sy, Z = z + sz;
		face(m, new float[][] {{x, y, z}, {X, y, z}, {X, Y, z}, {x, Y, z}}, 0, 0, -1, u + sz, v + sz, sx, sy);
		face(m, new float[][] {{X, y, Z}, {x, y, Z}, {x, Y, Z}, {X, Y, Z}}, 0, 0, 1, u + sz * 2 + sx, v + sz, sx, sy);
		face(m, new float[][] {{x, y, Z}, {x, y, z}, {x, Y, z}, {x, Y, Z}}, -1, 0, 0, u, v + sz, sz, sy);
		face(m, new float[][] {{X, y, z}, {X, y, Z}, {X, Y, Z}, {X, Y, z}}, 1, 0, 0, u + sz + sx, v + sz, sz, sy);
		face(m, new float[][] {{x, y, Z}, {X, y, Z}, {X, y, z}, {x, y, z}}, 0, -1, 0, u + sz, v, sx, sz);
		face(m, new float[][] {{x, Y, z}, {X, Y, z}, {X, Y, Z}, {x, Y, Z}}, 0, 1, 0, u + sz + sx, v, sx, sz);
		return m;
	}

	static void face(Mesh m, float[][] p, float nx, float ny, float nz, float u, float v, float du, float dv) {
		float[][] t = {{u, v}, {u + du, v}, {u + du, v + dv}, {u, v + dv}};
		for (int i = 0; i < 4; i++) m.vertex(p[i][0], p[i][1], p[i][2], nx, ny, nz, t[i][0] / 64f, t[i][1] / 64f, 1);
	}

	static Matrix4f part(Matrix4f view, float[] p) {
		return new Matrix4f(view).translate(p[0], p[1], p[2]).rotateZ(p[5]).rotateY(p[4]).rotateX(p[3]);
	}

	static void shot(String label, GunPose p, float cam, float crouch, float pitch) throws Exception {
		Raster r = new Raster(w, h, new Matrix4f().perspective((float) Math.toRadians(38), w / (float) h, 0.1f, 50), 0x8FB0A0);
		GunSolver s = new GunSolver().solve(p, crouch, pitch, 0);
		Matrix4f view = new Matrix4f().translate(0, -1.0f, -4.0f).rotateX((float) Math.toRadians(10)).rotateY((float) Math.toRadians(cam)).rotateY((float) Math.PI).translate(0, s.body[1], 0);
		view.scale(-0.9375f, -0.9375f, 0.9375f).translate(0, -1.501f, 0).scale(1f / 16f);
		Painter.Texture t = Painter.Texture.SKIN;
		float lw = 1 - p.get(GunPose.LEFT_OUT);
		float[] left = {5, 2 + 3.2f * crouch, 0, 0, 0, 0};
		for (int i = 0; i < 6; i++) left[i] += (s.left[i] - left[i]) * lw;
		Matrix4f head = new Matrix4f(view).translate(0, 4.2f * crouch, 0).rotateX(pitch + p.get(GunPose.HEAD_PITCH));
		r.draw(box(-4, -8, -4, 8, 8, 8, 0, 0), head, t, 0xFFFFFF, 0);
		r.draw(box(-4, 0, -2, 8, 12, 4, 16, 16), new Matrix4f(view).translate(0, 3.2f * crouch, 0).rotateZ(s.torso[2]).rotateY(s.torso[1]).rotateX(s.torso[0]), t, 0xFFFFFF, 0);
		r.draw(box(-3, -2, -2, 4, 12, 4, 40, 16), part(view, s.right), t, 0xFFFFFF, 0);
		r.draw(box(-1, -2, -2, 4, 12, 4, 32, 48), part(view, left), t, 0xFFFFFF, 0);
		float ly = 12 + 0.2f * crouch, lz = 0.1f + 3.9f * crouch;
		r.draw(box(-2, 0, -2, 4, 12, 4, 0, 16), new Matrix4f(view).translate(-1.9f, ly, lz).rotateZ(s.rightLeg[2]).rotateY(s.rightLeg[1]).rotateX(s.rightLeg[0]), t, 0xFFFFFF, 0);
		r.draw(box(-2, 0, -2, 4, 12, 4, 16, 48), new Matrix4f(view).translate(1.9f, ly, lz).rotateZ(s.leftLeg[2]).rotateY(s.leftLeg[1]).rotateX(s.leftLeg[0]), t, 0xFFFFFF, 0);
		RevolverDrawer.Look k = new RevolverDrawer.Look();
		k.crane = p.get(GunPose.CRANE);
		k.core = 0x62B4FF;
		RevolverDrawer.draw(r, new Matrix4f(view).mul(s.scene).mul(s.gun), k, false);
		GearMesh.drawEyes(r, new Matrix4f(head).rotateZ((float) Math.PI), k.theme, 1, 0, 0, 0);
		Graphics2D g = (Graphics2D) sheet.getGraphics();
		g.drawImage(r.image(), n % cols * w, n / cols * h, null);
		g.setColor(Color.WHITE);
		g.drawString(label, n % cols * w + 6, n / cols * h + 14);
		n++;
	}

	static void motion(String name, GunMotion m, float cam, float... at) throws Exception {
		for (float t : at) shot(name + " " + t, m.body(t), cam, 0, 0);
	}

	public static void main(String[] a) throws Exception {
		sheet = new BufferedImage(cols * w, 5 * h, BufferedImage.TYPE_INT_RGB);
		GunPose idle = GunPose.body().set(GunPose.STANCE, 1), aim = GunPose.bodyAim().set(GunPose.STANCE, 1), touch = aim.copy().left(-5.2f, 3.6f, -2.8f, 0, 0, 0), two = aim.copy().set(GunPose.ATTACH, 1).gun(1.2f, -2.2f, -10.6f, 0, 0, 0).torso(0.12f, 0.02f, 0);
		shot("idle", idle, -30, 0, 0);
		shot("idle", idle, 50, 0, 0);
		shot("aim link", touch, -35, 0, 0);
		shot("aim link", touch, 40, 0, -0.5f);
		shot("aim solo", two, -30, 0, 0);
		shot("crouch", two, -60, 1, 0.3f);
		shot("back", touch, 200, 0, 0);
		motion("reload", GunMotions.RELOAD, -25, 0.1f, 0.22f, 0.3f, 0.45f, 0.62f, 0.76f, 0.83f);
		motion("link", GunMotions.LINK, -20, 0.18f, 0.4f, 0.55f, 0.7f);
		motion("draw", GunMotions.DRAW, -35, 0.2f, 0.45f, 0.7f);
		motion("throw", GunMotions.THROW, -30, 0.2f, 0.38f);
		motion("tap", GunMotions.TAP, -20, 0.42f);
		motion("surge", GunMotions.SURGE, -25, 0.3f, 0.6f, 0.8f);
		motion("core", GunMotions.CORE_SWAP, -25, 0.5f);
		motion("spin", GunMotions.FLOURISH, -35, 0.3f, 0.5f, 0.75f);
		ImageIO.write(sheet, "png", new File(a[0]));
	}
}
