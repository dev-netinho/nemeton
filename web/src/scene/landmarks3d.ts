import * as THREE from "three";
import { TUTORIALS, type TutorialId } from "../data/nemeton";

interface GuideRig {
  readonly id: TutorialId;
  readonly root: THREE.Group;
  readonly head: THREE.Mesh;
  readonly haloRing: THREE.Mesh;
  readonly baseY: number;
}

interface LandmarkNode {
  readonly id: TutorialId;
  readonly root: THREE.Group;
  readonly crystal: THREE.Mesh;
  readonly orbitGroup: THREE.Group;
  readonly ring: THREE.Mesh;
}

export interface TutorialLandmarks3DHandle {
  readonly group: THREE.Group;
  setFocused(id: TutorialId | null): void;
  update(elapsed: number, cameraPos: THREE.Vector3): void;
  dispose(): void;
}

export function createTutorialLandmarks3D(): TutorialLandmarks3DHandle {
  const group = new THREE.Group();
  group.name = "TutorialLandmarks3D";

  const nodes = new Map<TutorialId, LandmarkNode>();
  const figures = new Map<TutorialId, GuideRig>();
  const disposables: Array<{ dispose: () => void }> = [];
  const loader = new THREE.TextureLoader();

  const crystalGeo = new THREE.OctahedronGeometry(0.95, 0);
  const cubeGeo = new THREE.BoxGeometry(0.72, 0.72, 0.72);
  const haloGeo = new THREE.RingGeometry(1.4, 1.9, 24);
  const perimeterGeo = new THREE.EdgesGeometry(new THREE.BoxGeometry(6.8, 2.8, 6.8));

  const legGeo = new THREE.BoxGeometry(0.42, 1.05, 0.42);
  const bodyGeo = new THREE.BoxGeometry(0.92, 1.15, 0.52);
  const armGeo = new THREE.BoxGeometry(0.36, 1.05, 0.42);
  const headGeo = new THREE.BoxGeometry(0.92, 0.92, 0.92);
  const figureHaloGeo = new THREE.RingGeometry(1.05, 1.42, 32);

  disposables.push(
    crystalGeo,
    cubeGeo,
    haloGeo,
    perimeterGeo,
    legGeo,
    bodyGeo,
    armGeo,
    headGeo,
    figureHaloGeo,
  );

  for (const chapter of TUTORIALS) {
    const color = new THREE.Color(chapter.accentHex);

    if (chapter.guideFigure) {
      const fig = chapter.guideFigure;
      const figRoot = new THREE.Group();
      const [sx, sy, sz] = fig.spot;
      figRoot.position.set(sx + 0.5, sy, sz + 0.5);
      figRoot.rotation.y = THREE.MathUtils.degToRad(-fig.yawDeg);

      const tunicMat = new THREE.MeshStandardMaterial({
        color: fig.tunicHex,
        roughness: 0.72,
        metalness: 0.08,
      });
      const trouserMat = new THREE.MeshStandardMaterial({
        color: 0x263147,
        roughness: 0.85,
      });
      const hairMat = new THREE.MeshStandardMaterial({
        color: fig.hairHex,
        roughness: 0.78,
      });
      const skinMat = new THREE.MeshStandardMaterial({
        color: 0xdab392,
        roughness: 0.78,
      });

      const portraitTex = loader.load(fig.headPortrait);
      portraitTex.colorSpace = THREE.SRGBColorSpace;
      portraitTex.magFilter = THREE.NearestFilter;
      portraitTex.minFilter = THREE.NearestFilter;

      const faceMat = new THREE.MeshStandardMaterial({
        map: portraitTex,
        roughness: 0.58,
      });

      const figHaloMat = new THREE.MeshBasicMaterial({
        color,
        side: THREE.DoubleSide,
        transparent: true,
        opacity: 0.24,
        depthWrite: false,
      });

      disposables.push(tunicMat, trouserMat, hairMat, skinMat, portraitTex, faceMat, figHaloMat);

      const leftLeg = new THREE.Mesh(legGeo, trouserMat);
      leftLeg.position.set(-0.23, 0.525, 0);
      const rightLeg = new THREE.Mesh(legGeo, trouserMat);
      rightLeg.position.set(0.23, 0.525, 0);

      const torso = new THREE.Mesh(bodyGeo, tunicMat);
      torso.position.set(0, 1.62, 0);

      const leftArm = new THREE.Mesh(armGeo, tunicMat);
      leftArm.position.set(-0.66, 1.6, 0);
      const rightArm = new THREE.Mesh(armGeo, tunicMat);
      rightArm.position.set(0.66, 1.6, 0);

      const head = new THREE.Mesh(headGeo, [hairMat, hairMat, hairMat, skinMat, faceMat, hairMat]);
      head.position.set(0, 2.68, 0);

      const figHalo = new THREE.Mesh(figureHaloGeo, figHaloMat);
      figHalo.rotation.x = -Math.PI / 2;
      figHalo.position.set(0, 0.08, 0);

      figRoot.add(leftLeg, rightLeg, torso, leftArm, rightArm, head, figHalo);
      group.add(figRoot);

      figures.set(chapter.id, {
        id: chapter.id,
        root: figRoot,
        head,
        haloRing: figHalo,
        baseY: sy,
      });
    }

    const root = new THREE.Group();
    const [lx, ly, lz] = chapter.landmarkSpot;
    root.position.set(lx, ly, lz);

    const crystalMat = new THREE.MeshStandardMaterial({
      color,
      emissive: color,
      emissiveIntensity: 0.72,
      roughness: 0.22,
      metalness: 0.16,
      flatShading: true,
      transparent: true,
      opacity: 0.75,
    });
    disposables.push(crystalMat);

    const crystal = new THREE.Mesh(crystalGeo, crystalMat);
    crystal.position.set(0, 4.4, 0);
    crystal.scale.set(0.75, 1.2, 0.75);
    root.add(crystal);

    const ringMat = new THREE.MeshBasicMaterial({
      color,
      side: THREE.DoubleSide,
      transparent: true,
      opacity: chapter.guideFigure ? 0 : 0.22,
      depthWrite: false,
    });
    disposables.push(ringMat);

    const ring = new THREE.Mesh(haloGeo, ringMat);
    ring.rotation.x = -Math.PI / 2;
    ring.position.set(0, 0.16, 0);
    ring.visible = !chapter.guideFigure;
    root.add(ring);

    const orbitGroup = new THREE.Group();
    orbitGroup.position.set(0, 4.0, 0);

    if (chapter.id === "santuario") {
      const borderMat = new THREE.LineBasicMaterial({
        color: 0x4ade80,
        transparent: true,
        opacity: 0.82,
      });
      disposables.push(borderMat);
      const borderLines = new THREE.LineSegments(perimeterGeo, borderMat);
      borderLines.position.set(-2.5, -2.2, 0);
      orbitGroup.add(borderLines);
    } else if (chapter.id === "bosses") {
      const relicColors = [0xef4444, 0xa872ff, 0x52e5ff, 0x4ade80];
      relicColors.forEach((hex, idx) => {
        const angle = (idx / relicColors.length) * Math.PI * 2;
        const mat = new THREE.MeshStandardMaterial({
          color: hex,
          emissive: hex,
          emissiveIntensity: 0.95,
          roughness: 0.25,
          metalness: 0.2,
        });
        disposables.push(mat);
        const sat = new THREE.Mesh(cubeGeo, mat);
        sat.position.set(Math.cos(angle) * 2.4, 0.4, Math.sin(angle) * 2.4);
        orbitGroup.add(sat);
      });
    } else if (chapter.id === "cerco") {
      const tntMat = new THREE.MeshStandardMaterial({
        color: 0xef4444,
        emissive: 0xb91c1c,
        emissiveIntensity: 0.9,
        roughness: 0.4,
      });
      const obsMat = new THREE.MeshStandardMaterial({
        color: 0x261a38,
        emissive: 0x6b21a8,
        emissiveIntensity: 0.55,
        roughness: 0.48,
      });
      const goldMat = new THREE.MeshStandardMaterial({
        color: 0xfacc15,
        emissive: 0xd97706,
        emissiveIntensity: 0.85,
        roughness: 0.25,
      });
      disposables.push(tntMat, obsMat, goldMat);
      const mats = [tntMat, obsMat, tntMat, goldMat];
      mats.forEach((mat, k) => {
        const a = (k / mats.length) * Math.PI * 2;
        const sat = new THREE.Mesh(cubeGeo, mat);
        sat.position.set(Math.cos(a) * 2.2, 0.4, Math.sin(a) * 2.2);
        orbitGroup.add(sat);
      });
    } else if (chapter.id === "mercado") {
      const gemColors = [0x4ade80, 0x52e5ff];
      gemColors.forEach((hex, idx) => {
        const mat = new THREE.MeshStandardMaterial({
          color: hex,
          emissive: hex,
          emissiveIntensity: 0.95,
          roughness: 0.18,
        });
        disposables.push(mat);
        const sat = new THREE.Mesh(cubeGeo, mat);
        sat.position.set(idx === 0 ? -1.8 : 1.8, 0.5, 0);
        sat.rotation.set(0.6, 0.7, 0.4);
        orbitGroup.add(sat);
      });
    } else if (chapter.id === "coroa") {
      const crownColors = [0xfacc15, 0x4ade80, 0x52e5ff, 0xf472b6];
      crownColors.forEach((hex, k) => {
        const mat = new THREE.MeshStandardMaterial({
          color: hex,
          emissive: hex,
          emissiveIntensity: 0.88,
          roughness: 0.22,
          metalness: 0.3,
        });
        disposables.push(mat);
        const a = (k / crownColors.length) * Math.PI * 2;
        const sat = new THREE.Mesh(cubeGeo, mat);
        sat.scale.setScalar(0.68);
        sat.position.set(Math.cos(a) * 2.2, 0.3, Math.sin(a) * 2.2);
        orbitGroup.add(sat);
      });
    }

    root.add(orbitGroup);
    group.add(root);

    nodes.set(chapter.id, {
      id: chapter.id,
      root,
      crystal,
      orbitGroup,
      ring,
    });
  }

  let focusedId: TutorialId | null = null;
  const worldPos = new THREE.Vector3();

  return {
    group,
    setFocused(id: TutorialId | null): void {
      focusedId = id;
    },
    update(elapsed: number, cameraPos: THREE.Vector3): void {
      let figIndex = 0;
      for (const rig of figures.values()) {
        const active = rig.id === focusedId;
        const bob = Math.sin(elapsed * 2.2 + figIndex * 1.1) * (active ? 0.1 : 0.035);
        rig.root.position.y = rig.baseY + Math.max(0, bob);

        const haloMat = rig.haloRing.material as THREE.MeshBasicMaterial;
        const targetOpacity = active ? 0.62 : 0.18;
        haloMat.opacity += (targetOpacity - haloMat.opacity) * 0.12;
        const targetScale = active ? 1.24 + Math.sin(elapsed * 3.4) * 0.06 : 0.86;
        rig.haloRing.scale.setScalar(targetScale);

        if (active) {
          rig.root.getWorldPosition(worldPos);
          const dx = cameraPos.x - worldPos.x;
          const dz = cameraPos.z - worldPos.z;
          const desiredYaw = Math.atan2(dx, dz) - rig.root.rotation.y;
          const clampedYaw = THREE.MathUtils.clamp(
            Math.atan2(Math.sin(desiredYaw), Math.cos(desiredYaw)),
            -0.85,
            0.85,
          );
          rig.head.rotation.y += (clampedYaw - rig.head.rotation.y) * 0.12;
        } else {
          rig.head.rotation.y += (Math.sin(elapsed * 0.85 + figIndex) * 0.2 - rig.head.rotation.y) * 0.06;
        }
        figIndex += 1;
      }

      let index = 0;
      for (const node of nodes.values()) {
        const active = node.id === focusedId;
        const bob = Math.sin(elapsed * 2.1 + index * 1.15) * (active ? 0.35 : 0.16);
        node.crystal.position.y = 4.4 + bob;
        node.crystal.rotation.y = elapsed * (active ? 1.55 : 0.65);

        const targetScale = active ? 1.05 : 0.45;
        const currentScale = node.crystal.scale.x / 0.75;
        const nextScale = currentScale + (targetScale - currentScale) * 0.1;
        node.crystal.scale.set(0.75 * nextScale, 1.2 * nextScale, 0.75 * nextScale);

        const cMat = node.crystal.material as THREE.MeshStandardMaterial;
        const targetOpacity = active ? 0.94 : focusedId === null ? 0.32 : 0.08;
        cMat.opacity += (targetOpacity - cMat.opacity) * 0.1;
        cMat.emissiveIntensity += ((active ? 1.5 : 0.45) - cMat.emissiveIntensity) * 0.1;

        node.orbitGroup.visible = active;
        if (active) {
          node.orbitGroup.rotation.y = elapsed * (node.id === "santuario" ? 0.0 : 0.95);
        }

        const rMat = node.ring.material as THREE.MeshBasicMaterial;
        const targetRingOpacity = !node.ring.visible ? 0 : active ? 0.56 : focusedId === null ? 0.14 : 0.04;
        rMat.opacity += (targetRingOpacity - rMat.opacity) * 0.12;
        const ringScale = active ? 1.22 + Math.sin(elapsed * 3.0) * 0.06 : 0.68;
        node.ring.scale.setScalar(ringScale);

        index += 1;
      }
    },
    dispose(): void {
      for (const d of disposables) {
        d.dispose();
      }
    },
  };
}
