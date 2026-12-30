import * as THREE from "three";
import type { EditionId } from "../data/nemeton";

interface RingState {
  readonly id: EditionId;
  readonly pivot: THREE.Group;
  readonly mesh: THREE.Mesh;
  readonly material: THREE.MeshStandardMaterial;
  readonly midRadius: number;
  readonly baseTiltX: number;
  readonly baseTiltZ: number;
  readonly baseSpeed: number;
  readonly anchorFront: boolean;
  spinAngle: number;
  angularVelocity: number;
}

export interface ArmillaryHandle {
  readonly group: THREE.Group;
  setHighlightedEdition(id: EditionId | null): void;
  setPartedForFocus(parted: boolean): void;
  setCursorInfluence(nx: number, ny: number): void;
  update(dt: number, elapsed: number): void;
  getAnchorWorld(id: EditionId, camera: THREE.Camera, target: THREE.Vector3): THREE.Vector3;
  dispose(): void;
}

interface RingTheme {
  readonly stoneBase: string;
  readonly stoneAlt: string;
  readonly mortar: string;
  readonly trim: string;
  readonly trimBright: string;
  readonly textColor: string;
  readonly emissive: number;
}

function createMinecraftRingTexture(
  engravingText: string,
  includeCoords: boolean,
  theme: RingTheme,
): THREE.CanvasTexture {
  const canvas = document.createElement("canvas");
  canvas.width = 2048;
  canvas.height = 64;
  const ctx = canvas.getContext("2d");

  if (ctx) {
    ctx.fillStyle = theme.stoneBase;
    ctx.fillRect(0, 0, canvas.width, canvas.height);

    const blockW = 128;
    for (let x = 0; x < canvas.width; x += blockW) {
      ctx.fillStyle = (x / blockW) % 2 === 0 ? theme.stoneBase : theme.stoneAlt;
      ctx.fillRect(x, 8, blockW, canvas.height - 16);
      ctx.fillStyle = theme.mortar;
      ctx.fillRect(x, 8, 2, canvas.height - 16);
    }

    ctx.fillStyle = theme.trim;
    ctx.fillRect(0, 0, canvas.width, 6);
    ctx.fillRect(0, canvas.height - 6, canvas.width, 6);
    ctx.fillStyle = theme.trimBright;
    ctx.fillRect(0, 1, canvas.width, 2);
    ctx.fillRect(0, canvas.height - 3, canvas.width, 2);

    ctx.font = "600 18px 'JetBrains Mono', monospace";
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";

    const drawPlaque = (label: string, cx: number, width: number): void => {
      ctx.fillStyle = theme.mortar;
      ctx.fillRect(cx - width / 2, 12, width, canvas.height - 24);
      ctx.fillStyle = theme.stoneBase;
      ctx.fillRect(cx - width / 2 + 2, 14, width - 4, canvas.height - 28);
      ctx.fillStyle = theme.textColor;
      ctx.fillText(label, cx, canvas.height * 0.52);
    };

    if (includeCoords) {
      drawPlaque("X 1340 · Y 72 · Z 1460", canvas.width * 0.75, 340);
      drawPlaque(engravingText, canvas.width * 0.25, 340);
    } else {
      drawPlaque(engravingText, canvas.width * 0.25, 310);
      drawPlaque(engravingText, canvas.width * 0.75, 310);
    }
  }

  const texture = new THREE.CanvasTexture(canvas);
  texture.wrapS = THREE.RepeatWrapping;
  texture.wrapT = THREE.ClampToEdgeWrapping;
  texture.magFilter = THREE.LinearFilter;
  texture.minFilter = THREE.LinearMipmapLinearFilter;
  texture.generateMipmaps = true;
  texture.colorSpace = THREE.SRGBColorSpace;
  texture.anisotropy = 8;
  return texture;
}

function assignPolarRingUVs(
  geometry: THREE.BufferGeometry,
  innerRadius: number,
  outerRadius: number,
  flipV: boolean,
): void {
  const posAttr = geometry.getAttribute("position");
  const uvAttr = geometry.getAttribute("uv");
  if (!posAttr || !uvAttr) {
    return;
  }
  const span = Math.max(0.001, outerRadius - innerRadius);
  for (let i = 0; i < posAttr.count; i += 3) {
    const triU = [0, 0, 0];
    const triV = [0, 0, 0];
    for (let k = 0; k < 3; k += 1) {
      const idx = i + k;
      const x = posAttr.getX(idx);
      const z = posAttr.getZ(idx);
      const r = Math.hypot(x, z);
      const angle = Math.atan2(z, x);
      triU[k] = (1 - (((angle / (Math.PI * 2)) + 1) % 1)) % 1;
      const rawV = THREE.MathUtils.clamp((r - innerRadius) / span, 0, 1);
      triV[k] = flipV ? 1 - rawV : rawV;
    }
    const maxU = Math.max(triU[0]!, triU[1]!, triU[2]!);
    const minU = Math.min(triU[0]!, triU[1]!, triU[2]!);
    if (maxU - minU > 0.5) {
      for (let k = 0; k < 3; k += 1) {
        if ((triU[k] ?? 0) < 0.5) {
          triU[k] = (triU[k] ?? 0) + 1;
        }
      }
    }
    for (let k = 0; k < 3; k += 1) {
      uvAttr.setXY(i + k, triU[k] ?? 0, triV[k] ?? 0);
    }
  }
  uvAttr.needsUpdate = true;
}

function flipCylinderInsideOut(geometry: THREE.BufferGeometry): THREE.BufferGeometry {
  const nonIndexed = geometry.index ? geometry.toNonIndexed() : geometry;
  const posAttr = nonIndexed.getAttribute("position");
  const normAttr = nonIndexed.getAttribute("normal");
  const uvAttr = nonIndexed.getAttribute("uv");
  if (posAttr && normAttr && uvAttr) {
    for (let i = 0; i < posAttr.count; i += 3) {
      for (const attr of [posAttr, normAttr]) {
        const x1 = attr.getX(i + 1);
        const y1 = attr.getY(i + 1);
        const z1 = attr.getZ(i + 1);
        attr.setXYZ(i + 1, attr.getX(i + 2), attr.getY(i + 2), attr.getZ(i + 2));
        attr.setXYZ(i + 2, x1, y1, z1);
      }
      const u1 = uvAttr.getX(i + 1);
      const v1 = uvAttr.getY(i + 1);
      uvAttr.setXY(i + 1, uvAttr.getX(i + 2), uvAttr.getY(i + 2));
      uvAttr.setXY(i + 2, u1, v1);
    }
    for (let i = 0; i < normAttr.count; i += 1) {
      normAttr.setXYZ(i, -normAttr.getX(i), -normAttr.getY(i), -normAttr.getZ(i));
      uvAttr.setX(i, 1 - uvAttr.getX(i));
    }
    posAttr.needsUpdate = true;
    normAttr.needsUpdate = true;
    uvAttr.needsUpdate = true;
  }
  if (nonIndexed !== geometry) {
    geometry.dispose();
  }
  return nonIndexed;
}

function createFlatBandRing(radius: number, thickness: number, height: number): THREE.BufferGeometry {
  const innerRadius = radius - thickness;
  const segments = 64;

  const outerRaw = new THREE.CylinderGeometry(radius, radius, height, segments, 1, true);
  const outer = outerRaw.toNonIndexed();
  outerRaw.dispose();

  const innerRaw = new THREE.CylinderGeometry(innerRadius, innerRadius, height, segments, 1, true);
  const inner = flipCylinderInsideOut(innerRaw);

  const topRaw = new THREE.RingGeometry(innerRadius, radius, segments, 1);
  topRaw.rotateX(-Math.PI / 2);
  topRaw.translate(0, height / 2, 0);
  const top = topRaw.toNonIndexed();
  topRaw.dispose();
  assignPolarRingUVs(top, innerRadius, radius, true);

  const bottomRaw = new THREE.RingGeometry(innerRadius, radius, segments, 1);
  bottomRaw.rotateX(Math.PI / 2);
  bottomRaw.translate(0, -height / 2, 0);
  const bottom = bottomRaw.toNonIndexed();
  bottomRaw.dispose();
  assignPolarRingUVs(bottom, innerRadius, radius, false);

  const parts = [outer, inner, top, bottom];
  let totalVerts = 0;
  for (const g of parts) {
    const pAttr = g.getAttribute("position");
    if (pAttr) {
      totalVerts += pAttr.count;
    }
  }

  const pos = new Float32Array(totalVerts * 3);
  const norm = new Float32Array(totalVerts * 3);
  const uv = new Float32Array(totalVerts * 2);

  let offset = 0;
  for (const g of parts) {
    const pAttr = g.getAttribute("position");
    const nAttr = g.getAttribute("normal");
    const uAttr = g.getAttribute("uv");
    if (pAttr && nAttr && uAttr) {
      pos.set(pAttr.array as Float32Array, offset * 3);
      norm.set(nAttr.array as Float32Array, offset * 3);
      uv.set(uAttr.array as Float32Array, offset * 2);
      offset += pAttr.count;
    }
    g.dispose();
  }

  const merged = new THREE.BufferGeometry();
  merged.setAttribute("position", new THREE.BufferAttribute(pos, 3));
  merged.setAttribute("normal", new THREE.BufferAttribute(norm, 3));
  merged.setAttribute("uv", new THREE.BufferAttribute(uv, 2));
  return merged;
}

export function createArmillaryRings(envMap: THREE.Texture): ArmillaryHandle {
  const group = new THREE.Group();
  group.name = "EditionArmillaryRings";
  group.position.set(0, 6.0, 0);

  const disposables: Array<{ dispose: () => void }> = [];

  const configs: ReadonlyArray<{
    id: EditionId;
    radius: number;
    thickness: number;
    height: number;
    tiltX: number;
    tiltZ: number;
    speed: number;
    anchorFront: boolean;
    label: string;
    includeCoords: boolean;
    theme: RingTheme;
  }> = [
    {
      id: "java",
      radius: 59.5,
      thickness: 1.9,
      height: 1.35,
      tiltX: -0.14,
      tiltZ: -0.18,
      speed: 0.022,
      anchorFront: false,
      label: "JAVA · 26.3 / 26.4.1",
      includeCoords: false,
      theme: {
        stoneBase: "#1c2a23",
        stoneAlt: "#203028",
        mortar: "#121c17",
        trim: "#2f9e57",
        trimBright: "#54d685",
        textColor: "#b8ebd0",
        emissive: 0x10381e,
      },
    },
    {
      id: "bedrock",
      radius: 63.0,
      thickness: 1.9,
      height: 1.35,
      tiltX: 0.15,
      tiltZ: 0.19,
      speed: -0.019,
      anchorFront: false,
      label: "BEDROCK · 26.40–26.71",
      includeCoords: false,
      theme: {
        stoneBase: "#1b2a33",
        stoneAlt: "#20323c",
        mortar: "#121c22",
        trim: "#2ea3bd",
        trimBright: "#66dbf0",
        textColor: "#bfeef7",
        emissive: 0x0e333d,
      },
    },
    {
      id: "horizon",
      radius: 67.0,
      thickness: 3.1,
      height: 1.5,
      tiltX: 0.055,
      tiltZ: -0.01,
      speed: 0.0,
      anchorFront: true,
      label: "HORIZON · RUST EDITION",
      includeCoords: true,
      theme: {
        stoneBase: "#2d241d",
        stoneAlt: "#352a22",
        mortar: "#1b1511",
        trim: "#b87138",
        trimBright: "#e39c58",
        textColor: "#f2dec4",
        emissive: 0x3b210e,
      },
    },
  ];

  const rings = new Map<EditionId, RingState>();

  for (const cfg of configs) {
    const pivot = new THREE.Group();
    pivot.rotation.set(cfg.tiltX, 0, cfg.tiltZ);

    const tex = createMinecraftRingTexture(cfg.label, cfg.includeCoords, cfg.theme);
    const geom = createFlatBandRing(cfg.radius, cfg.thickness, cfg.height);
    const mat = new THREE.MeshStandardMaterial({
      map: tex,
      envMap,
      envMapIntensity: 0.35,
      color: 0xffffff,
      roughness: 0.56,
      metalness: 0.28,
      emissive: cfg.theme.emissive,
      emissiveIntensity: 0.28,
      transparent: true,
      opacity: 0.96,
    });
    disposables.push(tex, geom, mat);

    const mesh = new THREE.Mesh(geom, mat);
    pivot.add(mesh);
    group.add(pivot);

    rings.set(cfg.id, {
      id: cfg.id,
      pivot,
      mesh,
      material: mat,
      midRadius: cfg.radius - cfg.thickness * 0.5,
      baseTiltX: cfg.tiltX,
      baseTiltZ: cfg.tiltZ,
      baseSpeed: cfg.speed,
      anchorFront: cfg.anchorFront,
      spinAngle: 0,
      angularVelocity: cfg.speed,
    });
  }

  let highlighted: EditionId | null = null;
  let partedForFocus = false;
  let cursorX = 0;
  let cursorY = 0;
  let smoothCursorX = 0;
  let smoothCursorY = 0;
  let currentScale = 1.0;

  const camRight = new THREE.Vector3();
  const camForward = new THREE.Vector3();
  const desiredWorldDir = new THREE.Vector3();
  const invQuat = new THREE.Quaternion();
  const localDir = new THREE.Vector3();

  return {
    group,
    setHighlightedEdition(id: EditionId | null): void {
      if (id && id !== highlighted) {
        const ring = rings.get(id);
        if (ring && !ring.anchorFront) {
          ring.angularVelocity += ring.baseSpeed >= 0 ? 0.42 : -0.42;
        }
      }
      highlighted = id;
    },
    setPartedForFocus(parted: boolean): void {
      partedForFocus = parted;
    },
    setCursorInfluence(nx: number, ny: number): void {
      cursorX = nx;
      cursorY = ny;
    },
    update(dt: number, elapsed: number): void {
      const clampedDt = Math.min(dt, 0.05);
      smoothCursorX += (cursorX - smoothCursorX) * Math.min(1, clampedDt * 4.5);
      smoothCursorY += (cursorY - smoothCursorY) * Math.min(1, clampedDt * 4.5);

      const targetScale = partedForFocus ? 1.32 : 1.0;
      currentScale += (targetScale - currentScale) * Math.min(1, clampedDt * 4.2);
      group.scale.setScalar(currentScale);

      for (const ring of rings.values()) {
        const isHighlighted = highlighted === ring.id;
        if (ring.anchorFront) {
          ring.mesh.rotation.y = Math.sin(elapsed * 0.25) * 0.055;
        } else {
          const speedTarget = isHighlighted ? ring.baseSpeed * 2.5 : ring.baseSpeed;
          ring.angularVelocity += (speedTarget - ring.angularVelocity) * Math.min(1, clampedDt * 3.0);
          ring.spinAngle += ring.angularVelocity * clampedDt;
          ring.mesh.rotation.y = ring.spinAngle;
        }

        const cursorWeight = ring.anchorFront ? 0.025 : 0.07;
        const swayX = Math.sin(elapsed * 0.45 + (ring.id === "java" ? 0 : 2.1)) * 0.014;
        const targetTiltX = ring.baseTiltX + smoothCursorY * cursorWeight + swayX;
        const targetTiltZ = ring.baseTiltZ - smoothCursorX * cursorWeight;

        ring.pivot.rotation.x += (targetTiltX - ring.pivot.rotation.x) * Math.min(1, clampedDt * 5.0);
        ring.pivot.rotation.z += (targetTiltZ - ring.pivot.rotation.z) * Math.min(1, clampedDt * 5.0);

        const targetOpacity = partedForFocus ? 0.05 : highlighted && !isHighlighted ? 0.36 : 0.78;
        ring.material.opacity += (targetOpacity - ring.material.opacity) * Math.min(1, clampedDt * 5.5);
        ring.material.depthWrite = ring.material.opacity > 0.5;

        const targetEmissive = isHighlighted ? 0.85 : 0.18;
        ring.material.emissiveIntensity +=
          (targetEmissive - ring.material.emissiveIntensity) * Math.min(1, clampedDt * 6.0);
      }
    },
    getAnchorWorld(id: EditionId, camera: THREE.Camera, target: THREE.Vector3): THREE.Vector3 {
      const ring = rings.get(id);
      if (!ring) {
        return target.set(0, 0, 0);
      }
      camera.matrixWorld.extractBasis(camRight, target, camForward);
      camRight.y = 0;
      camForward.y = 0;
      if (camRight.lengthSq() < 1e-4) {
        camRight.set(1, 0, 0);
      } else {
        camRight.normalize();
      }
      if (camForward.lengthSq() < 1e-4) {
        camForward.set(0, 0, 1);
      } else {
        camForward.normalize();
      }

      if (id === "java") {
        desiredWorldDir.copy(camRight).multiplyScalar(-0.96).addScaledVector(camForward, 0.28);
      } else if (id === "bedrock") {
        desiredWorldDir.copy(camRight).multiplyScalar(0.96).addScaledVector(camForward, 0.28);
      } else {
        desiredWorldDir.copy(camRight).multiplyScalar(-0.80).addScaledVector(camForward, 0.60);
      }

      ring.pivot.getWorldQuaternion(invQuat).invert();
      localDir.copy(desiredWorldDir).applyQuaternion(invQuat);
      localDir.y = 0;
      if (localDir.lengthSq() < 1e-4) {
        localDir.set(-1, 0, 0);
      } else {
        localDir.normalize();
      }

      target.copy(localDir).multiplyScalar(ring.midRadius);
      ring.pivot.localToWorld(target);
      return target;
    },
    dispose(): void {
      for (const d of disposables) {
        d.dispose();
      }
    },
  };
}
