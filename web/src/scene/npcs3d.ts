import * as THREE from "three";
import { RESIDENTS, type ResidentId } from "../data/nemeton";

export interface ResidentRig {
  readonly id: ResidentId;
  readonly root: THREE.Group;
  readonly head: THREE.Mesh;
  readonly haloRing: THREE.Mesh;
  readonly baseY: number;
}

export interface Residents3DHandle {
  readonly group: THREE.Group;
  readonly rigs: ReadonlyMap<ResidentId, ResidentRig>;
  setFocused(id: ResidentId | null): void;
  update(elapsed: number, cameraPos: THREE.Vector3): void;
  dispose(): void;
}

const HAIR_TONES: Record<ResidentId, number> = {
  eira: 0xc29855,
  mara: 0x4b2f24,
  borin: 0x3b271e,
  tarin: 0x2e2724,
  nara: 0x5c3778,
};

export function createResidents3D(): Residents3DHandle {
  const group = new THREE.Group();
  group.name = "SanctuaryResidents";
  const rigs = new Map<ResidentId, ResidentRig>();
  const loader = new THREE.TextureLoader();
  const disposables: Array<{ dispose: () => void }> = [];

  const legGeo = new THREE.BoxGeometry(0.42, 1.05, 0.42);
  const bodyGeo = new THREE.BoxGeometry(0.92, 1.15, 0.52);
  const armGeo = new THREE.BoxGeometry(0.36, 1.05, 0.42);
  const headGeo = new THREE.BoxGeometry(0.92, 0.92, 0.92);
  const haloGeo = new THREE.RingGeometry(1.15, 1.52, 32);
  disposables.push(legGeo, bodyGeo, armGeo, headGeo, haloGeo);

  for (const resident of RESIDENTS) {
    const root = new THREE.Group();
    const [sx, sy, sz] = resident.spot;
    root.position.set(sx + 0.5, sy, sz + 0.5);
    root.rotation.y = THREE.MathUtils.degToRad(-resident.yawDeg);

    const accent = new THREE.Color(resident.accentHex);
    const tunicMat = new THREE.MeshStandardMaterial({
      color: accent.clone().multiplyScalar(0.78),
      roughness: 0.72,
      metalness: 0.08,
    });
    const trouserMat = new THREE.MeshStandardMaterial({
      color: 0x263147,
      roughness: 0.85,
    });
    const hairMat = new THREE.MeshStandardMaterial({
      color: HAIR_TONES[resident.id],
      roughness: 0.78,
    });
    const skinMat = new THREE.MeshStandardMaterial({
      color: 0xdab392,
      roughness: 0.78,
    });
    disposables.push(tunicMat, trouserMat, hairMat, skinMat);

    const portraitTex = loader.load(resident.headPortrait);
    portraitTex.colorSpace = THREE.SRGBColorSpace;
    portraitTex.magFilter = THREE.NearestFilter;
    portraitTex.minFilter = THREE.NearestFilter;
    disposables.push(portraitTex);

    const faceMat = new THREE.MeshStandardMaterial({
      map: portraitTex,
      roughness: 0.6,
    });
    disposables.push(faceMat);

    const headMats = [hairMat, hairMat, hairMat, skinMat, faceMat, hairMat];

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

    const head = new THREE.Mesh(headGeo, headMats);
    head.position.set(0, 2.68, 0);

    const haloMat = new THREE.MeshBasicMaterial({
      color: accent,
      side: THREE.DoubleSide,
      transparent: true,
      opacity: 0.22,
      blending: THREE.AdditiveBlending,
      depthWrite: false,
    });
    disposables.push(haloMat);

    const haloRing = new THREE.Mesh(haloGeo, haloMat);
    haloRing.rotation.x = -Math.PI / 2;
    haloRing.position.set(0, 0.08, 0);

    root.add(leftLeg, rightLeg, torso, leftArm, rightArm, head, haloRing);
    group.add(root);

    rigs.set(resident.id, {
      id: resident.id,
      root,
      head,
      haloRing,
      baseY: sy,
    });
  }

  let focusedId: ResidentId | null = null;
  const worldPos = new THREE.Vector3();

  return {
    group,
    rigs,
    setFocused(id: ResidentId | null): void {
      focusedId = id;
    },
    update(elapsed: number, cameraPos: THREE.Vector3): void {
      let index = 0;
      for (const rig of rigs.values()) {
        const active = rig.id === focusedId;
        const bob = Math.sin(elapsed * 2.2 + index * 1.1) * (active ? 0.1 : 0.035);
        rig.root.position.y = rig.baseY + Math.max(0, bob);

        const haloMat = rig.haloRing.material as THREE.MeshBasicMaterial;
        const targetOpacity = active ? 0.88 : 0.16;
        haloMat.opacity += (targetOpacity - haloMat.opacity) * 0.12;
        const targetScale = active ? 1.25 + Math.sin(elapsed * 3.4) * 0.08 : 0.82;
        rig.haloRing.scale.setScalar(targetScale);

        if (active) {
          rig.root.getWorldPosition(worldPos);
          const dx = cameraPos.x - worldPos.x;
          const dz = cameraPos.z - worldPos.z;
          const desiredYaw = Math.atan2(dx, dz) - rig.root.rotation.y;
          const clampedYaw = THREE.MathUtils.clamp(
            Math.atan2(Math.sin(desiredYaw), Math.cos(desiredYaw)),
            -0.75,
            0.75,
          );
          rig.head.rotation.y += (clampedYaw - rig.head.rotation.y) * 0.1;
        } else {
          rig.head.rotation.y += (Math.sin(elapsed * 0.9 + index) * 0.22 - rig.head.rotation.y) * 0.05;
        }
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
