import * as THREE from "three";
import { TUTORIALS, type TutorialId } from "../data/nemeton";

interface LandmarkNode {
  readonly id: TutorialId;
  readonly root: THREE.Group;
  readonly crystal: THREE.Mesh;
  readonly orbitGroup: THREE.Group;
  readonly ring: THREE.Mesh;
  readonly baseY: number;
}

export interface TutorialLandmarks3DHandle {
  readonly group: THREE.Group;
  setFocused(id: TutorialId | null): void;
  update(elapsed: number): void;
  dispose(): void;
}

export function createTutorialLandmarks3D(): TutorialLandmarks3DHandle {
  const group = new THREE.Group();
  group.name = "TutorialLandmarks3D";

  const nodes = new Map<TutorialId, LandmarkNode>();
  const disposables: Array<{ dispose: () => void }> = [];

  const crystalGeo = new THREE.OctahedronGeometry(1.15, 0);
  const cubeGeo = new THREE.BoxGeometry(0.68, 0.68, 0.68);
  const haloGeo = new THREE.RingGeometry(1.9, 2.55, 4);
  const perimeterGeo = new THREE.EdgesGeometry(new THREE.BoxGeometry(7.2, 2.8, 7.2));
  disposables.push(crystalGeo, cubeGeo, haloGeo, perimeterGeo);

  for (const chapter of TUTORIALS) {
    const root = new THREE.Group();
    const [lx, ly, lz] = chapter.landmarkSpot;
    root.position.set(lx, ly, lz);

    const color = new THREE.Color(chapter.accentHex);

    const crystalMat = new THREE.MeshStandardMaterial({
      color,
      emissive: color,
      emissiveIntensity: 0.75,
      roughness: 0.2,
      metalness: 0.18,
      flatShading: true,
      transparent: true,
      opacity: 0.78,
    });
    disposables.push(crystalMat);

    const crystal = new THREE.Mesh(crystalGeo, crystalMat);
    crystal.position.set(0, 3.2, 0);
    crystal.scale.set(0.85, 1.35, 0.85);
    root.add(crystal);

    const ringMat = new THREE.MeshBasicMaterial({
      color,
      side: THREE.DoubleSide,
      transparent: true,
      opacity: 0.24,
      blending: THREE.AdditiveBlending,
      depthWrite: false,
    });
    disposables.push(ringMat);

    const ring = new THREE.Mesh(haloGeo, ringMat);
    ring.rotation.x = -Math.PI / 2;
    ring.rotation.z = Math.PI / 4;
    ring.position.set(0, 0.18, 0);
    root.add(ring);

    const orbitGroup = new THREE.Group();
    orbitGroup.position.set(0, 3.2, 0);

    if (chapter.id === "santuario") {
      const borderMat = new THREE.LineBasicMaterial({
        color: 0x4ade80,
        transparent: true,
        opacity: 0.35,
      });
      disposables.push(borderMat);
      const borderLines = new THREE.LineSegments(perimeterGeo, borderMat);
      borderLines.position.set(0, -1.6, 0);
      orbitGroup.add(borderLines);
    } else if (chapter.id === "bosses") {
      const relicColors = [0xef4444, 0xa872ff, 0x52e5ff, 0x4ade80];
      relicColors.forEach((hex, idx) => {
        const angle = (idx / relicColors.length) * Math.PI * 2;
        const mat = new THREE.MeshStandardMaterial({
          color: hex,
          emissive: hex,
          emissiveIntensity: 0.9,
          roughness: 0.25,
          metalness: 0.2,
        });
        disposables.push(mat);
        const sat = new THREE.Mesh(cubeGeo, mat);
        sat.position.set(Math.cos(angle) * 2.5, 0, Math.sin(angle) * 2.5);
        orbitGroup.add(sat);
      });
    } else if (chapter.id === "cerco") {
      const tntMat = new THREE.MeshStandardMaterial({
        color: 0xef4444,
        emissive: 0xb91c1c,
        emissiveIntensity: 0.85,
        roughness: 0.4,
      });
      const obsMat = new THREE.MeshStandardMaterial({
        color: 0x261a38,
        emissive: 0x581c87,
        emissiveIntensity: 0.45,
        roughness: 0.5,
      });
      disposables.push(tntMat, obsMat);
      for (let k = 0; k < 3; k += 1) {
        const a = (k / 3) * Math.PI * 2;
        const sat = new THREE.Mesh(cubeGeo, k === 0 ? obsMat : tntMat);
        sat.position.set(Math.cos(a) * 2.2, 0, Math.sin(a) * 2.2);
        orbitGroup.add(sat);
      }
    } else if (chapter.id === "mercado") {
      const gemColors = [0x4ade80, 0x52e5ff];
      gemColors.forEach((hex, idx) => {
        const mat = new THREE.MeshStandardMaterial({
          color: hex,
          emissive: hex,
          emissiveIntensity: 0.9,
          roughness: 0.18,
        });
        disposables.push(mat);
        const sat = new THREE.Mesh(cubeGeo, mat);
        sat.position.set(idx === 0 ? -1.9 : 1.9, 0.2, 0);
        sat.rotation.set(0.6, 0.7, 0.4);
        orbitGroup.add(sat);
      });
    } else if (chapter.id === "coroa") {
      const goldMat = new THREE.MeshStandardMaterial({
        color: 0xfacc15,
        emissive: 0xd97706,
        emissiveIntensity: 0.85,
        roughness: 0.22,
        metalness: 0.35,
      });
      disposables.push(goldMat);
      for (let k = 0; k < 4; k += 1) {
        const a = (k / 4) * Math.PI * 2;
        const sat = new THREE.Mesh(cubeGeo, goldMat);
        sat.scale.setScalar(0.65);
        sat.position.set(Math.cos(a) * 2.1, 0.35, Math.sin(a) * 2.1);
        orbitGroup.add(sat);
      }
    }

    root.add(orbitGroup);
    group.add(root);

    nodes.set(chapter.id, {
      id: chapter.id,
      root,
      crystal,
      orbitGroup,
      ring,
      baseY: ly,
    });
  }

  let focusedId: TutorialId | null = null;

  return {
    group,
    setFocused(id: TutorialId | null): void {
      focusedId = id;
    },
    update(elapsed: number): void {
      let index = 0;
      for (const node of nodes.values()) {
        const active = node.id === focusedId;
        const bob = Math.sin(elapsed * 2.1 + index * 1.15) * (active ? 0.45 : 0.18);
        node.crystal.position.y = 3.2 + bob;
        node.crystal.rotation.y = elapsed * (active ? 1.55 : 0.65);

        const targetScale = active ? 1.25 : 0.52;
        const currentScale = node.crystal.scale.x / 0.85;
        const nextScale = currentScale + (targetScale - currentScale) * 0.1;
        node.crystal.scale.set(0.85 * nextScale, 1.35 * nextScale, 0.85 * nextScale);

        const cMat = node.crystal.material as THREE.MeshStandardMaterial;
        const targetOpacity = active ? 0.96 : focusedId === null ? 0.42 : 0.12;
        cMat.opacity += (targetOpacity - cMat.opacity) * 0.1;
        cMat.emissiveIntensity += ((active ? 1.7 : 0.55) - cMat.emissiveIntensity) * 0.1;

        node.orbitGroup.visible = active;
        if (active) {
          node.orbitGroup.rotation.y = elapsed * (node.id === "santuario" ? 0.0 : 0.95);
        }

        const rMat = node.ring.material as THREE.MeshBasicMaterial;
        const targetRingOpacity = active ? 0.85 : focusedId === null ? 0.14 : 0.04;
        rMat.opacity += (targetRingOpacity - rMat.opacity) * 0.12;
        const ringScale = active ? 1.4 + Math.sin(elapsed * 3.0) * 0.1 : 0.72;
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
