import bpy
import bmesh
import math
import os
from mathutils import Vector, Euler

OUT_DIR = os.path.abspath("assets/models")
os.makedirs(OUT_DIR, exist_ok=True)


def clear_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def make_mat(name, base_color, metallic=0.0, roughness=0.45, emission=None, emission_strength=0.0):
    mat = bpy.data.materials.new(name=name)
    mat.use_nodes = True
    nt = mat.node_tree
    bsdf = next(n for n in nt.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = (*base_color, 1.0)
    bsdf.inputs["Metallic"].default_value = metallic
    bsdf.inputs["Roughness"].default_value = roughness
    if emission is not None and emission_strength > 0.0:
        if "Emission" in bsdf.inputs:
            bsdf.inputs["Emission"].default_value = (*emission, 1.0)
        elif "Emission Color" in bsdf.inputs:
            bsdf.inputs["Emission Color"].default_value = (*emission, 1.0)
        if "Emission Strength" in bsdf.inputs:
            bsdf.inputs["Emission Strength"].default_value = emission_strength
    return mat


def add_mesh_obj(name, bm, mat=None, location=(0, 0, 0), rotation=(0, 0, 0), parent=None):
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    mesh = bpy.data.meshes.new(name + "_Mesh")
    bm.to_mesh(mesh)
    bm.free()
    # Smooth shading on polygons for clean stylized look
    for p in mesh.polygons:
        p.use_smooth = True
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.collection.objects.link(obj)
    obj.location = Vector(location)
    obj.rotation_euler = Euler(rotation, "XYZ")
    if mat is not None:
        obj.data.materials.append(mat)
    if parent is not None:
        obj.parent = parent
    return obj


def bm_box(sx, sy, sz, center=(0, 0, 0)):
    bm = bmesh.new()
    bmesh.ops.create_cube(bm, size=1.0)
    for v in bm.verts:
        v.co.x = v.co.x * sx + center[0]
        v.co.y = v.co.y * sy + center[1]
        v.co.z = v.co.z * sz + center[2]
    return bm


def bm_cyl(r1, r2, depth, segs=12, center=(0, 0, 0)):
    bm = bmesh.new()
    bmesh.ops.create_cone(
        bm,
        cap_ends=True,
        cap_tris=False,
        segments=segs,
        radius1=r1,
        radius2=r2,
        depth=depth,
    )
    for v in bm.verts:
        v.co += Vector(center)
    return bm


def bm_uv_sphere(radius, segs=14, rings=10, scale=(1, 1, 1), center=(0, 0, 0)):
    bm = bmesh.new()
    bmesh.ops.create_uvsphere(bm, u_segments=segs, v_segments=rings, radius=radius)
    for v in bm.verts:
        v.co.x = v.co.x * scale[0] + center[0]
        v.co.y = v.co.y * scale[1] + center[1]
        v.co.z = v.co.z * scale[2] + center[2]
    return bm


def bm_icosphere(radius, subdivs=1, scale=(1, 1, 1), center=(0, 0, 0)):
    bm = bmesh.new()
    bmesh.ops.create_icosphere(bm, subdivisions=subdivs, radius=radius)
    for v in bm.verts:
        v.co.x = v.co.x * scale[0] + center[0]
        v.co.y = v.co.y * scale[1] + center[1]
        v.co.z = v.co.z * scale[2] + center[2]
    return bm


def bm_torus(major_r, minor_r, maj_segs=18, min_segs=8, center=(0, 0, 0)):
    bm = bmesh.new()
    verts = []
    for i in range(maj_segs):
        theta = 2.0 * math.pi * i / maj_segs
        ct, st = math.cos(theta), math.sin(theta)
        ring = []
        for j in range(min_segs):
            phi = 2.0 * math.pi * j / min_segs
            r = major_r + minor_r * math.cos(phi)
            x = r * ct + center[0]
            y = r * st + center[1]
            z = minor_r * math.sin(phi) + center[2]
            ring.append(bm.verts.new((x, y, z)))
        verts.append(ring)
    for i in range(maj_segs):
        ni = (i + 1) % maj_segs
        for j in range(min_segs):
            nj = (j + 1) % min_segs
            bm.faces.new((verts[i][j], verts[ni][j], verts[ni][nj], verts[i][nj]))
    return bm


def qa_and_export(filename):
    bpy.context.view_layer.update()
    total_tris = 0
    mesh_objs = [o for o in bpy.context.scene.objects if o.type == "MESH"]
    assert len(mesh_objs) > 0, f"No meshes in {filename}"
    for o in mesh_objs:
        # Ensure clean geometry & scale
        assert all(abs(s - 1.0) < 1e-4 for s in o.scale), f"Unapplied scale on {o.name}: {o.scale}"
        bm = bmesh.new()
        bm.from_mesh(o.data)
        bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-5)
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
        bmesh.ops.triangulate(bm, faces=bm.faces)
        total_tris += len(bm.faces)
        bm.to_mesh(o.data)
        bm.free()
        assert len(o.data.materials) > 0, f"Missing material on {o.name}"

    out_path = os.path.join(OUT_DIR, filename)
    bpy.ops.export_scene.gltf(
        filepath=out_path,
        export_format="GLB",
        export_yup=True,
        export_apply=True,
        export_materials="EXPORT",
    )
    size_kb = os.path.getsize(out_path) / 1024.0
    assert size_kb > 0.5, f"Exported GLB too small: {out_path}"
    print(f"[QA PASS] {filename:26s} | objects={len(mesh_objs):2d} | tris={total_tris:5d} | size={size_kb:6.1f} KB")


# 1. Stylized Anime/Arcane Mage Character (articulated parts for procedural animation + hand-signs)
def build_mage_character():
    clear_scene()
    m_robe = make_mat("M_MageRobe", (0.12, 0.14, 0.30), metallic=0.1, roughness=0.55)
    m_trim = make_mat("M_MageGold", (0.95, 0.76, 0.28), metallic=0.85, roughness=0.25)
    m_skin = make_mat("M_MageSkin", (0.95, 0.78, 0.66), metallic=0.0, roughness=0.5)
    m_hair = make_mat("M_MageHair", (0.14, 0.10, 0.24), metallic=0.05, roughness=0.4)
    m_glow = make_mat("M_MageArcane", (0.30, 0.85, 1.0), metallic=0.1, roughness=0.2, emission=(0.30, 0.85, 1.0), emission_strength=3.5)
    m_boot = make_mat("M_MageBoot", (0.08, 0.08, 0.14), metallic=0.2, roughness=0.45)

    root = bpy.data.objects.new("MageRoot", None)
    bpy.context.collection.objects.link(root)

    # Legs (origin at hips z=0.82 so rotation swings naturally)
    add_mesh_obj("LeftLeg", bm_cyl(0.075, 0.09, 0.78, 10, (0, 0, -0.39)), m_boot, (-0.13, 0, 0.80), parent=root)
    add_mesh_obj("RightLeg", bm_cyl(0.075, 0.09, 0.78, 10, (0, 0, -0.39)), m_boot, (0.13, 0, 0.80), parent=root)

    # Lower tunic skirt flare
    add_mesh_obj("TunicSkirt", bm_cyl(0.32, 0.19, 0.56, 14, (0, 0, 0.0)), m_robe, (0, 0, 0.72), parent=root)

    # Torso + Sash + Arcane Core
    torso = add_mesh_obj("Torso", bm_cyl(0.18, 0.22, 0.54, 14, (0, 0, 0.27)), m_robe, (0, 0, 0.92), parent=root)
    add_mesh_obj("GoldBelt", bm_torus(0.20, 0.032, 16, 8, (0, 0, 0.04)), m_trim, (0, 0, 0.0), parent=torso)
    add_mesh_obj("ChestRune", bm_icosphere(0.065, 1, (1.0, 0.4, 1.2), (0, -0.20, 0.34)), m_glow, (0, 0, 0), parent=torso)

    # Flowing Anime Cloak / Scarf behind torso (+Y is back since -Y is front)
    add_mesh_obj("Cloak", bm_cyl(0.34, 0.20, 1.05, 10, (0, 0.16, -0.05)), m_robe, (0, 0, 0.42), (0.14, 0, 0), parent=torso)
    add_mesh_obj("ShoulderPadL", bm_uv_sphere(0.11, 10, 8, (1.2, 1.0, 0.65)), m_trim, (-0.26, 0, 0.48), parent=torso)
    add_mesh_obj("ShoulderPadR", bm_uv_sphere(0.11, 10, 8, (1.2, 1.0, 0.65)), m_trim, (0.26, 0, 0.48), parent=torso)

    # Head + Anime Hair + Glowing Eyes
    head = add_mesh_obj("Head", bm_uv_sphere(0.165, 14, 12, (0.95, 1.0, 1.08), (0, 0, 0.15)), m_skin, (0, 0, 0.56), parent=torso)
    add_mesh_obj("HairCrown", bm_uv_sphere(0.185, 12, 10, (1.02, 1.08, 1.02), (0, 0.02, 0.20)), m_hair, (0, 0, 0), parent=head)
    add_mesh_obj("HairSpikeL", bm_cyl(0.0, 0.075, 0.24, 6, (-0.12, 0.09, 0.08)), m_hair, (0, 0, 0), (0.35, 0, -0.35), parent=head)
    add_mesh_obj("HairSpikeR", bm_cyl(0.0, 0.075, 0.24, 6, (0.12, 0.09, 0.08)), m_hair, (0, 0, 0), (0.35, 0, 0.35), parent=head)
    add_mesh_obj("EyeL", bm_uv_sphere(0.026, 8, 6, (1.1, 0.5, 0.85)), m_glow, (-0.058, -0.15, 0.16), parent=head)
    add_mesh_obj("EyeR", bm_uv_sphere(0.026, 8, 6, (1.1, 0.5, 0.85)), m_glow, (0.058, -0.15, 0.16), parent=head)

    # Articulated Arms + Hands (pivots at shoulder and wrist for hand-signs & weapon swings!)
    left_arm = add_mesh_obj("LeftArm", bm_cyl(0.06, 0.075, 0.48, 10, (0, 0, -0.24)), m_robe, (-0.28, 0, 0.46), parent=torso)
    add_mesh_obj("LeftHand", bm_uv_sphere(0.055, 10, 8, (0.9, 1.1, 1.25)), m_skin, (0, 0, -0.50), parent=left_arm)

    right_arm = add_mesh_obj("RightArm", bm_cyl(0.06, 0.075, 0.48, 10, (0, 0, -0.24)), m_robe, (0.28, 0, 0.46), parent=torso)
    right_hand = add_mesh_obj("RightHand", bm_uv_sphere(0.055, 10, 8, (0.9, 1.1, 1.25)), m_skin, (0, 0, -0.50), parent=right_arm)

    # Weapon socket empty at right hand
    sock = bpy.data.objects.new("WeaponSocket", None)
    bpy.context.collection.objects.link(sock)
    sock.parent = right_hand
    sock.location = Vector((0, -0.04, -0.02))

    qa_and_export("mage_character.glb")


# 2. Staffs (Base + 3 unlockable styles)
def build_staff(filename, shaft_col, metal_col, crystal_col, ring_count=1):
    clear_scene()
    m_shaft = make_mat("M_StaffShaft", shaft_col, metallic=0.25, roughness=0.42)
    m_metal = make_mat("M_StaffMetal", metal_col, metallic=0.88, roughness=0.22)
    m_cryst = make_mat("M_StaffCrystal", crystal_col, metallic=0.1, roughness=0.15, emission=crystal_col, emission_strength=4.0)

    # Grip at origin (0,0,0), extends along +Z (top) and -Z (bottom)
    add_mesh_obj("Shaft", bm_cyl(0.028, 0.036, 1.75, 10, (0, 0, 0.25)), m_shaft)
    add_mesh_obj("Pommel", bm_icosphere(0.052, 1, (1, 1, 1.3), (0, 0, -0.64)), m_metal)
    add_mesh_obj("CrownCollar", bm_cyl(0.055, 0.085, 0.14, 12, (0, 0, 1.15)), m_metal)
    add_mesh_obj("CoreCrystal", bm_icosphere(0.11, 1, (0.85, 0.85, 1.55), (0, 0, 1.36)), m_cryst)
    for i in range(ring_count):
        r = 0.16 + i * 0.055
        rot = (math.radians(28 * (i + 1)), math.radians(20 * i), 0)
        add_mesh_obj(f"ArcaneRing_{i}", bm_torus(r, 0.016, 18, 8, (0, 0, 0)), m_metal, (0, 0, 1.36), rot)

    qa_and_export(filename)


# 3. Artifact: Arcane Runeblade Sword
def build_artifact_sword():
    clear_scene()
    m_hilt = make_mat("M_SwordHilt", (0.14, 0.12, 0.22), metallic=0.5, roughness=0.35)
    m_guard = make_mat("M_SwordGuard", (0.95, 0.78, 0.28), metallic=0.9, roughness=0.2)
    m_blade = make_mat("M_SwordBlade", (0.78, 0.86, 0.96), metallic=0.85, roughness=0.18)
    m_rune = make_mat("M_SwordRune", (0.28, 0.88, 1.0), metallic=0.1, roughness=0.15, emission=(0.28, 0.88, 1.0), emission_strength=4.5)

    add_mesh_obj("Grip", bm_cyl(0.026, 0.028, 0.30, 10, (0, 0, 0.0)), m_hilt)
    add_mesh_obj("Pommel", bm_icosphere(0.048, 1, (1, 1, 1), (0, 0, -0.17)), m_guard)
    add_mesh_obj("Crossguard", bm_box(0.36, 0.06, 0.06, (0, 0, 0.17)), m_guard)
    add_mesh_obj("GuardGem", bm_icosphere(0.052, 1, (1, 0.7, 1), (0, 0, 0.17)), m_rune)
    add_mesh_obj("BladeBody", bm_box(0.11, 0.028, 1.05, (0, 0, 0.72)), m_blade)
    add_mesh_obj("BladeTip", bm_cyl(0.062, 0.0, 0.24, 4, (0, 0, 1.36)), m_blade, (0, 0, 0), (0, 0, math.radians(45)))
    add_mesh_obj("BladeEnergyCore", bm_box(0.032, 0.034, 0.92, (0, 0, 0.68)), m_rune)

    qa_and_export("artifact_sword.glb")


# 4. Artifact: Astral Halberd Spear
def build_artifact_spear():
    clear_scene()
    m_shaft = make_mat("M_SpearShaft", (0.18, 0.12, 0.28), metallic=0.45, roughness=0.32)
    m_gold = make_mat("M_SpearGold", (0.96, 0.80, 0.30), metallic=0.9, roughness=0.2)
    m_tip = make_mat("M_SpearTip", (0.65, 0.32, 1.0), metallic=0.3, roughness=0.15, emission=(0.65, 0.32, 1.0), emission_strength=4.2)

    add_mesh_obj("SpearShaft", bm_cyl(0.026, 0.030, 2.05, 10, (0, 0, 0.32)), m_shaft)
    add_mesh_obj("SpearCollar", bm_cyl(0.05, 0.075, 0.14, 12, (0, 0, 1.38)), m_gold)
    add_mesh_obj("SpearWingL", bm_box(0.18, 0.03, 0.22, (-0.10, 0, 1.48)), m_gold, (0, 0, 0), (0, math.radians(24), 0))
    add_mesh_obj("SpearWingR", bm_box(0.18, 0.03, 0.22, (0.10, 0, 1.48)), m_gold, (0, 0, 0), (0, math.radians(-24), 0))
    add_mesh_obj("SpearHead", bm_cyl(0.085, 0.0, 0.48, 4, (0, 0, 1.68)), m_tip, (0, 0, 0), (0, 0, math.radians(45)))

    qa_and_export("artifact_spear.glb")


# 5. Enemy: Shadow Wisp
def build_enemy_wisp():
    clear_scene()
    m_body = make_mat("M_WispDark", (0.10, 0.05, 0.18), metallic=0.2, roughness=0.4)
    m_core = make_mat("M_WispCore", (0.85, 0.20, 0.95), metallic=0.1, roughness=0.15, emission=(0.85, 0.20, 0.95), emission_strength=4.5)

    add_mesh_obj("WispShell", bm_icosphere(0.38, 2, (1.0, 1.0, 1.25), (0, 0, 1.15)), m_body)
    add_mesh_obj("WispEye", bm_uv_sphere(0.16, 10, 8, (1.1, 0.6, 1.0), (0, -0.34, 1.18)), m_core)
    add_mesh_obj("WispRing", bm_torus(0.55, 0.035, 18, 8, (0, 0, 1.15)), m_core, (0, 0, 0), (0.35, 0.2, 0))
    add_mesh_obj("WispTail", bm_cyl(0.0, 0.22, 0.55, 10, (0, 0, 0.55)), m_body)

    qa_and_export("enemy_wisp.glb")


# 6. Enemy: Runic Sentinel Construct
def build_enemy_sentinel():
    clear_scene()
    m_stone = make_mat("M_SentinelStone", (0.24, 0.26, 0.34), metallic=0.3, roughness=0.65)
    m_glow = make_mat("M_SentinelGlow", (1.0, 0.38, 0.16), metallic=0.1, roughness=0.2, emission=(1.0, 0.38, 0.16), emission_strength=4.0)

    add_mesh_obj("LegsL", bm_box(0.28, 0.30, 0.85, (-0.28, 0, 0.425)), m_stone)
    add_mesh_obj("LegsR", bm_box(0.28, 0.30, 0.85, (0.28, 0, 0.425)), m_stone)
    add_mesh_obj("Chest", bm_box(0.92, 0.56, 0.88, (0, 0, 1.32)), m_stone)
    add_mesh_obj("Core", bm_icosphere(0.22, 1, (1, 0.6, 1.1), (0, -0.26, 1.34)), m_glow)
    add_mesh_obj("Head", bm_box(0.42, 0.38, 0.36, (0, 0, 1.98)), m_stone)
    add_mesh_obj("Visor", bm_box(0.32, 0.08, 0.10, (0, -0.18, 2.00)), m_glow)
    add_mesh_obj("ArmL", bm_box(0.26, 0.28, 0.96, (-0.64, 0, 1.24)), m_stone)
    add_mesh_obj("ArmR", bm_box(0.26, 0.28, 0.96, (0.64, 0, 1.24)), m_stone)

    qa_and_export("enemy_sentinel.glb")


# 7. Boss: Malakor, The Rift Archmage
def build_boss_malakor():
    clear_scene()
    m_obsidian = make_mat("M_MalakorObsidian", (0.09, 0.06, 0.14), metallic=0.45, roughness=0.35)
    m_gold = make_mat("M_MalakorGold", (0.95, 0.72, 0.24), metallic=0.9, roughness=0.2)
    m_rift = make_mat("M_MalakorRift", (0.95, 0.18, 0.45), metallic=0.1, roughness=0.15, emission=(0.95, 0.18, 0.45), emission_strength=5.0)

    add_mesh_obj("BossRobe", bm_cyl(0.85, 0.42, 1.85, 14, (0, 0, 0.925)), m_obsidian)
    add_mesh_obj("BossTorso", bm_cyl(0.42, 0.58, 1.05, 14, (0, 0, 2.35)), m_obsidian)
    add_mesh_obj("BossCore", bm_icosphere(0.26, 2, (1, 0.6, 1.3), (0, -0.45, 2.45)), m_rift)
    add_mesh_obj("BossCrown", bm_torus(0.42, 0.06, 16, 8, (0, 0, 3.35)), m_gold)
    add_mesh_obj("BossHead", bm_uv_sphere(0.34, 12, 10, (0.95, 1.0, 1.15), (0, 0, 3.15)), m_obsidian)
    add_mesh_obj("BossEyes", bm_box(0.38, 0.12, 0.10, (0, -0.30, 3.18)), m_rift)
    add_mesh_obj("BossHalo", bm_torus(1.25, 0.055, 24, 8, (0, 0.38, 2.85)), m_rift, (0, 0, 0), (math.radians(90), 0, 0))
    add_mesh_obj("BossPauldronL", bm_icosphere(0.36, 1, (1.3, 1.0, 0.85), (-0.75, 0, 2.75)), m_gold)
    add_mesh_obj("BossPauldronR", bm_icosphere(0.36, 1, (1.3, 1.0, 0.85), (0.75, 0, 2.75)), m_gold)

    qa_and_export("boss_malakor.glb")


# 8. Destructible Props (Pillar, Arcane Tower/Cottage, Crystal Obelisk)
def build_destructible_pillar():
    clear_scene()
    m_stone = make_mat("M_PillarStone", (0.58, 0.56, 0.62), metallic=0.05, roughness=0.72)
    m_rune = make_mat("M_PillarRune", (0.28, 0.82, 1.0), metallic=0.1, roughness=0.2, emission=(0.28, 0.82, 1.0), emission_strength=3.0)

    add_mesh_obj("Base", bm_box(1.15, 1.15, 0.45, (0, 0, 0.225)), m_stone)
    add_mesh_obj("Column", bm_cyl(0.42, 0.38, 3.10, 10, (0, 0, 2.00)), m_stone)
    add_mesh_obj("RuneBand", bm_torus(0.42, 0.04, 16, 8, (0, 0, 2.00)), m_rune)
    add_mesh_obj("Cap", bm_box(1.15, 1.15, 0.40, (0, 0, 3.75)), m_stone)

    qa_and_export("destructible_pillar.glb")


def build_destructible_tower():
    clear_scene()
    m_wall = make_mat("M_TowerWall", (0.76, 0.72, 0.66), metallic=0.0, roughness=0.78)
    m_roof = make_mat("M_TowerRoof", (0.22, 0.30, 0.58), metallic=0.1, roughness=0.48)
    m_win = make_mat("M_TowerWindow", (1.0, 0.82, 0.35), metallic=0.0, roughness=0.2, emission=(1.0, 0.82, 0.35), emission_strength=2.8)

    add_mesh_obj("Body", bm_cyl(1.45, 1.32, 3.20, 10, (0, 0, 1.60)), m_wall)
    add_mesh_obj("Roof", bm_cyl(1.78, 0.0, 2.10, 10, (0, 0, 4.25)), m_roof)
    add_mesh_obj("Window", bm_box(0.55, 0.16, 0.75, (0, -1.36, 1.95)), m_win)

    qa_and_export("destructible_tower.glb")


def build_destructible_obelisk():
    clear_scene()
    m_obs = make_mat("M_ObeliskDark", (0.16, 0.15, 0.24), metallic=0.35, roughness=0.4)
    m_cryst = make_mat("M_ObeliskCrystal", (0.68, 0.30, 1.0), metallic=0.1, roughness=0.15, emission=(0.68, 0.30, 1.0), emission_strength=4.2)

    add_mesh_obj("Pedestal", bm_box(1.3, 1.3, 0.55, (0, 0, 0.275)), m_obs)
    add_mesh_obj("Spire", bm_cyl(0.52, 0.14, 3.40, 4, (0, 0, 2.25)), m_obs)
    add_mesh_obj("ApexCrystal", bm_icosphere(0.38, 1, (0.8, 0.8, 1.5), (0, 0, 4.35)), m_cryst)

    qa_and_export("destructible_obelisk.glb")


if __name__ == "__main__":
    build_mage_character()
    build_staff("staff_base.glb", (0.32, 0.20, 0.12), (0.85, 0.70, 0.28), (0.28, 0.86, 1.0), ring_count=1)
    build_staff("staff_gilded.glb", (0.90, 0.76, 0.34), (1.0, 0.88, 0.45), (1.0, 0.84, 0.24), ring_count=2)
    build_staff("staff_void.glb", (0.10, 0.06, 0.14), (0.78, 0.18, 0.32), (0.95, 0.16, 0.42), ring_count=2)
    build_staff("staff_sage.glb", (0.18, 0.32, 0.20), (0.75, 0.88, 0.52), (0.24, 0.96, 0.56), ring_count=2)
    build_artifact_sword()
    build_artifact_spear()
    build_enemy_wisp()
    build_enemy_sentinel()
    build_boss_malakor()
    build_destructible_pillar()
    build_destructible_tower()
    build_destructible_obelisk()
    print("ALL 13 BLENDER ASSETS GENERATED AND QA-VERIFIED.")
