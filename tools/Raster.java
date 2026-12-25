import com.smart_arsenal.client.render.Mesh;
import com.smart_arsenal.client.render.Painter;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** 게임 밖 미리보기용 소프트웨어 렌더러. 마인크래프트 엔티티 조명 식을 흉내 낸다. */
public class Raster implements Painter {
	static final int SS = 2;
	final int w, h;
	final float[] depth, color;
	final Matrix4f projection;
	static BufferedImage gear, steel, skin, light;
	Vector3f light0 = new Vector3f(0.2f, 1f, -0.7f).normalize(), light1 = new Vector3f(-0.2f, 1f, 0.7f).normalize();
	float ambient = 0.4f;
	int quads;

	Raster(int width, int height, Matrix4f projection, int bg) throws Exception {
		w = width * SS;
		h = height * SS;
		depth = new float[w * h];
		color = new float[w * h * 3];
		this.projection = projection;
		for (int i = 0; i < w * h; i++) {
			depth[i] = Float.MAX_VALUE;
			float k = 1f - 0.45f * (i / w) / h;
			color[i * 3] = (bg >> 16 & 255) / 255f * k;
			color[i * 3 + 1] = (bg >> 8 & 255) / 255f * k;
			color[i * 3 + 2] = (bg & 255) / 255f * k;
		}
		if (gear == null) {
			String root = "src/main/resources/assets/smart_arsenal/textures/entity/";
			gear = ImageIO.read(new File(root + "gear.png"));
			steel = ImageIO.read(new File(root + "steel.png"));
			light = ImageIO.read(new File(root + "light.png"));
			skin = ImageIO.read(new File("tools/preview_skin.png"));
		}
	}

	@Override
	public void draw(Mesh mesh, Matrix4f m, Texture texture, int tint, float power) {
		quads += mesh.quads();
		Matrix3f n = new Matrix3f(m).invert().transpose();
		float tr = (tint >> 16 & 255) / 255f, tg = (tint >> 8 & 255) / 255f, tb = (tint & 255) / 255f;
		boolean add = texture == Texture.STEEL || texture == Texture.LIGHT, cull = texture != Texture.SKIN;
		BufferedImage tex = texture == Texture.SKIN ? skin : texture == Texture.STEEL ? steel : texture == Texture.LIGHT ? light : gear;
		float[][] v = new float[4][];
		for (int q = 0; q < mesh.quads(); q++) {
			boolean clip = false;
			for (int k = 0; k < 4; k++) {
				int at = (q * 4 + k) * Mesh.STRIDE;
				float[] d = mesh.data;
				Vector4f p = new Vector4f(d[at], d[at + 1], d[at + 2], 1).mul(m);
				Vector3f nn = new Vector3f(d[at + 3], d[at + 4], d[at + 5]).mul(n).normalize();
				Vector4f c = new Vector4f(p).mul(projection);
				clip |= c.w <= 0.02f;
				float l = Math.min(1f, (Math.max(0, light0.dot(nn)) + Math.max(0, light1.dot(nn))) * 0.6f + ambient), u = d[at + 6], vv = d[at + 7], s = d[at + 8];
				if (texture == Texture.STEEL) {
					u = 0.5f + 0.49f * nn.x;
					vv = 0.5f - 0.49f * nn.y;
				}
				l = add ? power : l * (1 - power) + power;
				v[k] = new float[] {(c.x / c.w * 0.5f + 0.5f) * w, (0.5f - c.y / c.w * 0.5f) * h, c.z / c.w, 1 / c.w, u / c.w, vv / c.w, s * tr * l, s * tg * l, s * tb * l};
			}
			if (!clip) {
				tri(v[0], v[1], v[2], tex, add, cull);
				tri(v[0], v[2], v[3], tex, add, cull);
			}
		}
	}

	void tri(float[] a, float[] b, float[] c, BufferedImage tex, boolean add, boolean cull) {
		float area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
		if (Math.abs(area) < 1e-6f || cull && area > 0) {
			return;
		}
		int x0 = Math.max(0, (int) Math.min(a[0], Math.min(b[0], c[0]))), x1 = Math.min(w - 1, (int) Math.max(a[0], Math.max(b[0], c[0])) + 1);
		int y0 = Math.max(0, (int) Math.min(a[1], Math.min(b[1], c[1]))), y1 = Math.min(h - 1, (int) Math.max(a[1], Math.max(b[1], c[1])) + 1);
		int tw = tex.getWidth(), th = tex.getHeight();
		for (int y = y0; y <= y1; y++) {
			for (int x = x0; x <= x1; x++) {
				float px = x + 0.5f, py = y + 0.5f;
				float wb = ((px - a[0]) * (c[1] - a[1]) - (py - a[1]) * (c[0] - a[0])) / area, wc = ((b[0] - a[0]) * (py - a[1]) - (b[1] - a[1]) * (px - a[0])) / area, wa = 1 - wb - wc;
				if (wa < -1e-5f || wb < -1e-5f || wc < -1e-5f) {
					continue;
				}
				float z = wa * a[2] + wb * b[2] + wc * c[2];
				int i = y * w + x;
				if (z < -1 || z > 1 || (add ? z > depth[i] + 1e-6f : z > depth[i])) {
					continue;
				}
				float iw = wa * a[3] + wb * b[3] + wc * c[3], u = (wa * a[4] + wb * b[4] + wc * c[4]) / iw, v = (wa * a[5] + wb * b[5] + wc * c[5]) / iw;
				int argb = tex.getRGB(Math.floorMod((int) Math.floor(u * tw), tw), Math.floorMod((int) Math.floor(v * th), th));
				if ((argb >>> 24) < 26) {
					continue;
				}
				for (int k = 0; k < 3; k++) {
					float value = (argb >> 16 - k * 8 & 255) / 255f * (wa * a[6 + k] + wb * b[6 + k] + wc * c[6 + k]);
					color[i * 3 + k] = add ? color[i * 3 + k] + value : value;
				}
				if (!add) {
					depth[i] = z;
				}
			}
		}
	}

	BufferedImage image() {
		BufferedImage out = new BufferedImage(w / SS, h / SS, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < h / SS; y++) {
			for (int x = 0; x < w / SS; x++) {
				int rgb = 0;
				for (int c = 0; c < 3; c++) {
					float sum = 0;
					for (int k = 0; k < SS * SS; k++) {
						sum += Math.min(1, color[((y * SS + k / SS) * w + x * SS + k % SS) * 3 + c]);
					}
					rgb = rgb << 8 | (int) (sum * 255f / (SS * SS));
				}
				out.setRGB(x, y, rgb);
			}
		}
		return out;
	}
}
