// Exile Lantern offline preview: runs the pack's real sky and final (grade) programs in headless Chromium (WebGL2).
// It cannot show lighting, shadows, fog, water or materials: those need the game. Usage:
//   python3 make_glsl.py /tmp/el.json && node preview.js /tmp/el.json scenes.json out/
const fs = require('fs'), path = require('path');
const { chromium } = require('playwright');

(async () => {
  const [glslPath, scenesPath, outDir] = process.argv.slice(2);
  const glsl = JSON.parse(fs.readFileSync(glslPath, 'utf8'));
  const scenes = JSON.parse(fs.readFileSync(scenesPath, 'utf8'));
  fs.mkdirSync(outDir, { recursive: true });
  const browser = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  const page = await browser.newPage();
  page.on('console', m => console.log('page:', m.text()));
  await page.setContent('<canvas id=c></canvas>');
  for (const sc of scenes) {
    let img = null;
    if (sc.image) img = 'data:image/png;base64,' + fs.readFileSync(sc.image).toString('base64');
    const dataUrl = await page.evaluate(async ({ glsl, sc, img }) => {
      const W = sc.width || 960, H = sc.height || 540;
      const c = document.getElementById('c'); c.width = W; c.height = H;
      const gl = c.getContext('webgl2', { preserveDrawingBuffer: true });
      if (!gl.getExtension('EXT_color_buffer_float')) throw new Error('no float buffers');
      const vs = `#version 300 es
      out vec2 uv; void main(){ vec2 p = vec2((gl_VertexID<<1)&2, gl_VertexID&2); uv = p; gl_Position = vec4(p*2.0-1.0,0.0,1.0); }`;
      function prog(fsSrc) {
        const p = gl.createProgram();
        for (const [t, s] of [[gl.VERTEX_SHADER, vs], [gl.FRAGMENT_SHADER, fsSrc]]) {
          const sh = gl.createShader(t); gl.shaderSource(sh, s); gl.compileShader(sh);
          if (!gl.getShaderParameter(sh, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(sh));
          gl.attachShader(p, sh);
        }
        gl.linkProgram(p);
        if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p));
        return p;
      }
      // ---- camera and sun ----
      const deg = Math.PI / 180;
      const yaw = (sc.yaw || 0) * deg, pitch = (sc.pitch || 0) * deg, fov = 70 * deg;
      // world->view: rotate by -yaw about Y, then by -pitch about X (looking toward -Z at yaw 0)
      function mul(a, b) { const r = new Array(16).fill(0); for (let i=0;i<4;i++) for (let j=0;j<4;j++) for (let k=0;k<4;k++) r[j*4+i] += a[k*4+i]*b[j*4+k]; return r; }
      const cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
      const ry = [cy,0,sy,0, 0,1,0,0, -sy,0,cy,0, 0,0,0,1];
      const rx = [1,0,0,0, 0,cp,-sp,0, 0,sp,cp,0, 0,0,0,1];
      const view = mul(rx, ry);
      const inv = [view[0],view[4],view[8],0, view[1],view[5],view[9],0, view[2],view[6],view[10],0, 0,0,0,1];
      const near = 0.05, far = 256, a = W / H, f = 1 / Math.tan(fov / 2);
      const proj = [f/a,0,0,0, 0,f,0,0, 0,0,(far+near)/(near-far),-1, 0,0,2*far*near/(near-far),0];
      const projInv = [a/f,0,0,0, 0,1/f,0,0, 0,0,0,(near-far)/(2*far*near), 0,0,-1,(far+near)/(2*far*near)];
      const ang = sc.sunAngle * 2 * Math.PI, tilt = -22 * deg;
      let sw = [Math.cos(ang), Math.sin(ang), 0];
      sw = [sw[0], sw[1] * Math.cos(tilt), sw[1] * Math.sin(tilt)];
      const xf = (m, v) => [m[0]*v[0]+m[4]*v[1]+m[8]*v[2], m[1]*v[0]+m[5]*v[1]+m[9]*v[2], m[2]*v[0]+m[6]*v[1]+m[10]*v[2]];
      const sunView = xf(view, sw.map(x => x * 100));
      const moonView = sunView.map(x => -x);
      const shadowLight = sw[1] > -0.05 ? sunView : moonView;
      const U = Object.assign({
        gbufferModelView: view, gbufferModelViewInverse: inv, gbufferProjection: proj, gbufferProjectionInverse: projInv,
        sunPosition: sunView, moonPosition: moonView, shadowLightPosition: shadowLight,
        cameraPosition: [sc.x || 0, sc.y || 80, sc.z || 0], sunAngle: sc.sunAngle, viewWidth: W, viewHeight: H,
        frameTimeCounter: sc.time || 40.0, rainStrength: sc.rain || 0, wetness: sc.rain || 0, near, far,
        eyeBrightnessSmooth: [sc.lampEye || 0, sc.skyEye === undefined ? 240 : sc.skyEye], frameCounter: 7,
      }, sc.uniforms || {});
      function setU(p) {
        for (const [k, v] of Object.entries(U)) {
          const loc = gl.getUniformLocation(p, k); if (!loc) continue;
          if (Array.isArray(v)) {
            if (v.length === 16) gl.uniformMatrix4fv(loc, false, v);
            else if (k === 'eyeBrightnessSmooth') gl.uniform2i(loc, v[0], v[1]);
            else gl.uniform3fv(loc, v);
          } else if (k === 'frameCounter') gl.uniform1i(loc, v); else gl.uniform1f(loc, v);
        }
      }
      function target() {
        const t = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, t);
        const levels = Math.floor(Math.log2(Math.max(W, H))) + 1;
        gl.texStorage2D(gl.TEXTURE_2D, levels, gl.RGBA16F, W, H);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
        const fb = gl.createFramebuffer(); gl.bindFramebuffer(gl.FRAMEBUFFER, fb);
        gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, t, 0);
        return { t, fb };
      }
      gl.viewport(0, 0, W, H);
      const scene = target();
      if (img) {
        const im = new Image(); im.src = img; await im.decode();
        const src = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, src);
        gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, true);
        gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, im);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
        const p = prog(`#version 300 es
        precision highp float; uniform sampler2D img; uniform float gain; in vec2 uv; out vec4 o;
        void main(){ o = vec4(pow(texture(img, uv).rgb, vec3(2.2)) * gain, 1.0); }`);
        gl.useProgram(p); gl.uniform1i(gl.getUniformLocation(p, 'img'), 0); gl.uniform1f(gl.getUniformLocation(p, 'gain'), sc.gain || 0.85);
        gl.bindFramebuffer(gl.FRAMEBUFFER, scene.fb); gl.drawArrays(gl.TRIANGLES, 0, 3);
      } else {
        const p = prog(glsl[sc.sky]); gl.useProgram(p); setU(p);
        gl.bindFramebuffer(gl.FRAMEBUFFER, scene.fb); gl.drawArrays(gl.TRIANGLES, 0, 3);
      }
      gl.bindTexture(gl.TEXTURE_2D, scene.t); gl.generateMipmap(gl.TEXTURE_2D);
      const fp = prog(glsl[sc.final]); gl.useProgram(fp); setU(fp);
      gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, scene.t);
      gl.uniform1i(gl.getUniformLocation(fp, 'colortex0'), 0);
      gl.bindFramebuffer(gl.FRAMEBUFFER, null); gl.drawArrays(gl.TRIANGLES, 0, 3);
      return c.toDataURL('image/png');
    }, { glsl, sc, img });
    fs.writeFileSync(path.join(outDir, sc.name + '.png'), Buffer.from(dataUrl.split(',')[1], 'base64'));
    console.log('wrote', sc.name);
  }
  await browser.close();
})().catch(e => { console.error(e.message || e); process.exit(1); });
