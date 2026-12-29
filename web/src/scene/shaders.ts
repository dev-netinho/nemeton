import * as THREE from "three";

export interface AtmosphereHandle {
  readonly group: THREE.Group;
  update(elapsed: number, cursorX: number, cursorY: number): void;
  dispose(): void;
}

const BEACON_VERTEX = `
  varying vec2 vUv;
  varying float vWorldY;
  void main() {
    vUv = uv;
    vec4 worldPos = modelMatrix * vec4(position, 1.0);
    vWorldY = worldPos.y;
    gl_Position = projectionMatrix * viewMatrix * worldPos;
  }
`;

const BEACON_FRAGMENT = `
  uniform float uTime;
  uniform float uOpacity;
  varying vec2 vUv;
  varying float vWorldY;

  void main() {
    vec3 emeraldCyan = vec3(0.32, 0.94, 0.86);
    vec3 diamondCyan = vec3(0.32, 0.88, 1.0);
    vec3 amethystTop = vec3(0.66, 0.44, 1.0);

    float gradA = smoothstep(26.0, 58.0, vWorldY);
    float gradB = smoothstep(58.0, 96.0, vWorldY);
    vec3 baseCol = mix(emeraldCyan, diamondCyan, gradA);
    baseCol = mix(baseCol, amethystTop, gradB * 0.72);

    float scrollY = fract(vWorldY * 0.08 - uTime * 0.85);
    float pixelBand = step(0.18, fract(scrollY * 4.0)) * 0.14 + 0.86;
    float edgeFade = 1.0 - abs(vUv.x * 2.0 - 1.0) * 0.15;

    gl_FragColor = vec4(baseCol * pixelBand * edgeFade, uOpacity);
  }
`;

const SPORE_VERTEX = `
  attribute float aSize;
  attribute float aPhase;
  uniform float uTime;
  uniform vec2 uCursor;
  varying vec3 vColor;
  varying float vAlpha;

  void main() {
    vColor = color;
    vec3 p = position;
    p.y += mod(uTime * 1.15 + aPhase * 18.0, 94.0) - 47.0;
    p.x += sin(uTime * 0.45 + aPhase * 6.28) * 1.4 + uCursor.x * 3.0;
    p.z += cos(uTime * 0.42 + aPhase * 6.28) * 1.4 - uCursor.y * 2.0;

    vec4 mvPos = modelViewMatrix * vec4(p, 1.0);
    gl_Position = projectionMatrix * mvPos;
    gl_PointSize = clamp(aSize * (230.0 / max(28.0, -mvPos.z)), 2.0, 8.5);
    vAlpha = 0.32 + 0.56 * (0.5 + 0.5 * sin(uTime * 1.8 + aPhase * 12.0));
  }
`;

const SPORE_FRAGMENT = `
  varying vec3 vColor;
  varying float vAlpha;

  void main() {
    vec2 uv = abs(gl_PointCoord - vec2(0.5));
    float box = max(uv.x, uv.y);
    if (box > 0.46) discard;
    float core = box < 0.28 ? 1.0 : 0.62;
    gl_FragColor = vec4(vColor, core * vAlpha);
  }
`;

export function createAtmosphere(): AtmosphereHandle {
  const group = new THREE.Group();
  group.name = "MinecraftAtmosphere";
  const disposables: Array<{ dispose: () => void }> = [];

  const innerUniforms = {
    uTime: { value: 0 },
    uOpacity: { value: 0.92 },
  };
  const outerUniforms = {
    uTime: { value: 0 },
    uOpacity: { value: 0.28 },
  };

  const innerBeamGeo = new THREE.CylinderGeometry(1.75, 1.75, 224, 4, 1, true);
  const innerBeamMat = new THREE.ShaderMaterial({
    vertexShader: BEACON_VERTEX,
    fragmentShader: BEACON_FRAGMENT,
    uniforms: innerUniforms,
    transparent: true,
    depthWrite: false,
    blending: THREE.NormalBlending,
    side: THREE.DoubleSide,
  });
  const innerBeam = new THREE.Mesh(innerBeamGeo, innerBeamMat);
  innerBeam.position.set(0.5, 124, 0.5);
  group.add(innerBeam);

  const outerBeamGeo = new THREE.CylinderGeometry(3.0, 3.0, 224, 4, 1, true);
  const outerBeamMat = new THREE.ShaderMaterial({
    vertexShader: BEACON_VERTEX,
    fragmentShader: BEACON_FRAGMENT,
    uniforms: outerUniforms,
    transparent: true,
    depthWrite: false,
    blending: THREE.AdditiveBlending,
    side: THREE.DoubleSide,
  });
  const outerBeam = new THREE.Mesh(outerBeamGeo, outerBeamMat);
  outerBeam.position.set(0.5, 124, 0.5);
  group.add(outerBeam);
  disposables.push(innerBeamGeo, innerBeamMat, outerBeamGeo, outerBeamMat);

  const heartGeo = new THREE.OctahedronGeometry(3.4, 0);
  const heartMat = new THREE.MeshStandardMaterial({
    color: 0xc07dff,
    emissive: 0x8a3dff,
    emissiveIntensity: 1.75,
    roughness: 0.14,
    metalness: 0.15,
    flatShading: true,
  });
  const crystalHeart = new THREE.Mesh(heartGeo, heartMat);
  crystalHeart.position.set(0.5, 17.8, 3.8);
  crystalHeart.scale.set(0.92, 1.52, 0.92);
  group.add(crystalHeart);

  const heartGlowGeo = new THREE.OctahedronGeometry(4.6, 0);
  const heartGlowMat = new THREE.MeshBasicMaterial({
    color: 0x9b5eff,
    transparent: true,
    opacity: 0.24,
    blending: THREE.AdditiveBlending,
    depthWrite: false,
  });
  const heartGlow = new THREE.Mesh(heartGlowGeo, heartGlowMat);
  heartGlow.position.copy(crystalHeart.position);
  heartGlow.scale.set(0.96, 1.56, 0.96);
  group.add(heartGlow);
  disposables.push(heartGeo, heartMat, heartGlowGeo, heartGlowMat);

  const cloudGroup = new THREE.Group();
  const cloudMat = new THREE.MeshBasicMaterial({
    color: 0xc5dfd1,
    transparent: true,
    opacity: 0.085,
    depthWrite: false,
  });
  disposables.push(cloudMat);

  const cloudSpecs: ReadonlyArray<readonly [number, number, number, number, number]> = [
    [-92, 66, -78, 38, 16],
    [76, 70, -88, 44, 18],
    [-124, 58, -32, 30, 14],
    [118, 62, -26, 36, 14],
    [-28, 76, -118, 48, 18],
    [34, 72, -104, 34, 14],
  ];
  const cloudMeshes: THREE.Mesh[] = [];
  for (const [cx, cy, cz, w, d] of cloudSpecs) {
    const geo = new THREE.BoxGeometry(w, 3.2, d);
    disposables.push(geo);
    const mesh = new THREE.Mesh(geo, cloudMat);
    mesh.position.set(cx, cy, cz);
    cloudGroup.add(mesh);
    cloudMeshes.push(mesh);
  }
  group.add(cloudGroup);

  const sporeCount = 520;
  const positions = new Float32Array(sporeCount * 3);
  const colors = new Float32Array(sporeCount * 3);
  const sizes = new Float32Array(sporeCount);
  const phases = new Float32Array(sporeCount);

  const palette = [
    new THREE.Color(0x4ade80),
    new THREE.Color(0x52e5ff),
    new THREE.Color(0xffca64),
    new THREE.Color(0xb87dff),
    new THREE.Color(0xdcfce7),
  ];

  let seed = 42191;
  const rand = (): number => {
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
    return seed / 4294967296;
  };

  for (let i = 0; i < sporeCount; i += 1) {
    const radius = 16 + rand() * 140;
    const angle = rand() * Math.PI * 2;
    positions[i * 3] = Math.cos(angle) * radius;
    positions[i * 3 + 1] = (rand() - 0.35) * 90;
    positions[i * 3 + 2] = Math.sin(angle) * radius;

    const col = palette[Math.floor(rand() * palette.length)] ?? palette[0]!;
    colors[i * 3] = col.r;
    colors[i * 3 + 1] = col.g;
    colors[i * 3 + 2] = col.b;

    sizes[i] = 1.6 + rand() * 2.8;
    phases[i] = rand();
  }

  const sporeGeo = new THREE.BufferGeometry();
  sporeGeo.setAttribute("position", new THREE.BufferAttribute(positions, 3));
  sporeGeo.setAttribute("color", new THREE.BufferAttribute(colors, 3));
  sporeGeo.setAttribute("aSize", new THREE.BufferAttribute(sizes, 1));
  sporeGeo.setAttribute("aPhase", new THREE.BufferAttribute(phases, 1));

  const sporeUniforms = {
    uTime: { value: 0 },
    uCursor: { value: new THREE.Vector2(0, 0) },
  };

  const sporeMat = new THREE.ShaderMaterial({
    vertexShader: SPORE_VERTEX,
    fragmentShader: SPORE_FRAGMENT,
    uniforms: sporeUniforms,
    vertexColors: true,
    transparent: true,
    depthWrite: false,
    blending: THREE.AdditiveBlending,
  });
  const spores = new THREE.Points(sporeGeo, sporeMat);
  group.add(spores);
  disposables.push(sporeGeo, sporeMat);

  return {
    group,
    update(elapsed: number, cursorX: number, cursorY: number): void {
      innerUniforms.uTime.value = elapsed;
      outerUniforms.uTime.value = elapsed;
      innerBeam.rotation.y = elapsed * 0.65;
      outerBeam.rotation.y = -elapsed * 0.42;

      sporeUniforms.uTime.value = elapsed;
      sporeUniforms.uCursor.value.set(cursorX, cursorY);

      for (let i = 0; i < cloudMeshes.length; i += 1) {
        const mesh = cloudMeshes[i]!;
        const base = cloudSpecs[i]!;
        mesh.position.x = base[0] + Math.sin(elapsed * 0.06 + i * 1.4) * 14;
      }

      crystalHeart.rotation.y = elapsed * 0.72;
      heartGlow.rotation.y = -elapsed * 0.45;
      const yOff = 17.8 + Math.sin(elapsed * 2.1) * 0.45;
      crystalHeart.position.y = yOff;
      heartGlow.position.y = yOff;
      heartMat.emissiveIntensity = 1.65 + Math.sin(elapsed * 2.8) * 0.3;
    },
    dispose(): void {
      for (const d of disposables) {
        d.dispose();
      }
    },
  };
}
