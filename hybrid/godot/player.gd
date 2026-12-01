extends CharacterBody3D

var move_dir := Vector3.ZERO
var run := false
var want_jump := false
var gesture_left := 0.0
var cid := "M"
var skel: Skeleton3D
var ap: AnimationPlayer
var holder: Node3D
var cur := ""

const SPEED_W := 1.7
const SPEED_R := 3.4
const GRAV := 18.0
const JUMPV := 6.0

func _find(n: Node, cls: String) -> Node:
	if n.get_class() == cls:
		return n
	for c in n.get_children():
		var r = _find(c, cls)
		if r:
			return r
	return null

func setup(pcid: String):
	cid = pcid
	holder = Node3D.new()
	add_child(holder)
	var col := CollisionShape3D.new()
	var cap := CapsuleShape3D.new()
	cap.radius = 0.22
	cap.height = 1.35
	col.shape = cap
	col.position.y = 0.72
	add_child(col)
	var inst: Node3D = load("res://chars/rig_%s.glb" % cid).instantiate()
	holder.add_child(inst)
	skel = _find(inst, "Skeleton3D")
	ap = _find(inst, "AnimationPlayer")
	print("CLIPS ", cid, " ", ap.get_animation_list())
	# hair on the head bone
	var hair: Node3D = load("res://chars/hair_%s.glb" % cid).instantiate()
	holder.add_child(hair)
	var hb := skel.find_bone("mixamorig:Head")
	if hb < 0:
		hb = skel.find_bone("mixamorig_Head")
	var att := BoneAttachment3D.new()
	skel.add_child(att)
	att.bone_idx = hb
	holder.remove_child(hair)
	att.add_child(hair)
	# place the hair root so that at rest pose it lands exactly as authored (on the head);
	# bone rest transforms carry scale, so never compose with them
	hair.global_transform = inst.global_transform
	# shoes: skinned to the same skeleton, repoint the mesh skeleton
	var shoe: Node3D = load("res://chars/shoes_%s.glb" % cid).instantiate()
	holder.add_child(shoe)
	var cnt := 0
	for mi in shoe.find_children("*", "MeshInstance3D", true, false):
		mi.skeleton = mi.get_path_to(skel)
		cnt += 1
	print("SHOE_BIND ", cid, " meshes=", cnt)
	_setup_blink()

# ---- blinking: swap the eye decal texture (open / half / closed) at random intervals
var blink_mat: StandardMaterial3D
var tex_open: Texture2D
var tex_half: Texture2D
var tex_closed: Texture2D
var blink_t := -1.0
var next_blink := 3.0
var blink_auto := true
const BLINK_HALF := 0.04
const BLINK_CLOSED := 0.115
const BLINK_END := 0.155

func _setup_blink():
	var bd = skel.get_node_or_null("Brows_decal")
	if bd == null:
		print("BLINK_NO_DECAL ", cid)
		return
	var m = bd.get_active_material(0)
	if m == null or not (m is StandardMaterial3D):
		print("BLINK_NO_MAT ", cid)
		return
	blink_mat = m.duplicate()
	bd.set_surface_override_material(0, blink_mat)
	tex_open = blink_mat.albedo_texture
	tex_half = load("res://chars/decal_%s_half.png" % cid)
	tex_closed = load("res://chars/decal_%s_closed.png" % cid)
	next_blink = randf_range(2.0, 6.0)
	print("BLINK_READY ", cid)

func set_eye_state(i: int):
	if blink_mat == null:
		return
	blink_mat.albedo_texture = [tex_open, tex_half, tex_closed][i]

func _process(d: float):
	if blink_mat == null or not blink_auto:
		return
	if blink_t < 0.0:
		next_blink -= d
		if next_blink <= 0.0:
			blink_t = 0.0
		return
	blink_t += d
	if blink_t < BLINK_HALF:
		set_eye_state(1)
	elif blink_t < BLINK_CLOSED:
		set_eye_state(2)
	elif blink_t < BLINK_END:
		set_eye_state(1)
	else:
		set_eye_state(0)
		blink_t = -1.0
		next_blink = randf_range(2.0, 6.0)

func _pick(substr: String) -> String:
	for a in ap.get_animation_list():
		if substr.to_lower() in String(a).to_lower():
			return a
	return ""

func do_gesture(substr: String):
	var c := _pick(substr)
	if c == "":
		return
	ap.play(c, 0.15)
	cur = c
	gesture_left = ap.get_animation(c).length * 0.85

func _anim(d: float):
	if gesture_left > 0.0:
		gesture_left -= d
		return
	var hs := Vector2(velocity.x, velocity.z).length()
	var want := "idle"
	if not is_on_floor():
		want = "jump"
	elif hs > 2.3:
		want = "run"
	elif hs > 0.25:
		want = "walk"
	if want != cur:
		var c := _pick(want)
		if c != "":
			ap.play(c, 0.18)
			cur = c

func _physics_process(d: float):
	var sp := SPEED_R if run else SPEED_W
	var target := Vector3.ZERO
	if move_dir.length() > 0.01:
		target = move_dir.normalized() * sp
	velocity.x = target.x
	velocity.z = target.z
	if not is_on_floor():
		velocity.y -= GRAV * d
	elif want_jump:
		velocity.y = JUMPV
	want_jump = false
	move_and_slide()
	if move_dir.length() > 0.01:
		var tgt_yaw := atan2(move_dir.x, move_dir.z)
		holder.rotation.y = lerp_angle(holder.rotation.y, tgt_yaw, min(1.0, d * 10.0))
	_anim(d)
