extends Node3D
var holder: Node3D
var cam: Camera3D
var yaw := 0.0
var pitch := 0.0
var dist := 3.0
var wardrobe := false
var touches := {}
var last_pinch := 0.0
func _ready():
	var args := {}
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--") and a.contains("="):
			var kv = a.substr(2).split("=", true, 1)
			args[kv[0]] = kv[1]
	var cid = args.get("char", "M")
	if args.get("mode", "play") == "playground":
		var pg := Node3D.new(); pg.set_script(load("res://playground.gd")); add_child(pg); return
	var env := WorldEnvironment.new()
	env.environment = Environment.new()
	env.environment.background_mode = Environment.BG_COLOR
	env.environment.background_color = Color(0.64, 0.66, 0.7)
	env.environment.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	env.environment.ambient_light_color = Color(0.8, 0.8, 0.85)
	add_child(env)
	var l := DirectionalLight3D.new(); l.rotation_degrees = Vector3(-30, -20, 0); add_child(l)
	cam = Camera3D.new(); add_child(cam); wardrobe = args.get("mode", "play") == "wardrobe"; _update_cam()
	holder = Node3D.new(); add_child(holder)
	var scn: PackedScene = load("res://chars/char_%s.glb" % cid)
	if scn:
		var inst = scn.instantiate()
		holder.add_child(inst)
		_play(inst, args.get("anim", "Walk"))
	var ui := CanvasLayer.new(); add_child(ui)
	var lb := Label.new()
	lb.text = "%s | char=%s | session=%s | simulation only (hybrid link test)" % ["WARDROBE (drag to orbit, pinch to zoom)" if wardrobe else "Godot gameplay", cid, args.get("session", "-")]
	lb.position = Vector2(20, 40); lb.add_theme_font_size_override("font_size", 28); lb.autowrap_mode = TextServer.AUTOWRAP_WORD; lb.custom_minimum_size = Vector2(1000, 0)
	ui.add_child(lb)
	if wardrobe:
		var bk := Button.new(); bk.text = "BACK TO SHOP"; bk.position = Vector2(20, 860); bk.custom_minimum_size = Vector2(500, 70)
		bk.pressed.connect(func(): get_tree().quit())
		ui.add_child(bk)
	print("HYBRID_ARGS ", args, " loaded=", scn != null)
func _update_cam():
	pitch = clamp(pitch, -0.6, 0.8); dist = clamp(dist, 1.2, 5.0)
	var c := Vector3(0, 0.9, 0)
	cam.position = c + Vector3(sin(yaw) * cos(pitch), sin(pitch), cos(yaw) * cos(pitch)) * dist
	cam.look_at(c, Vector3.UP)
func _unhandled_input(e):
	if not wardrobe: return
	if e is InputEventScreenTouch:
		if e.pressed: touches[e.index] = e.position
		else: touches.erase(e.index)
		last_pinch = 0.0
	elif e is InputEventScreenDrag:
		touches[e.index] = e.position
		if touches.size() >= 2:
			var k = touches.keys()
			var dd: float = touches[k[0]].distance_to(touches[k[1]])
			if last_pinch > 0.0: dist -= (dd - last_pinch) * 0.01
			last_pinch = dd
		else:
			yaw -= e.relative.x * 0.01; pitch += e.relative.y * 0.01
		_update_cam()
	elif e is InputEventMouseMotion and (e.button_mask & MOUSE_BUTTON_MASK_LEFT):
		yaw -= e.relative.x * 0.01; pitch += e.relative.y * 0.01; _update_cam()
	elif e is InputEventMouseButton and e.pressed:
		if e.button_index == MOUSE_BUTTON_WHEEL_UP: dist -= 0.2; _update_cam()
		elif e.button_index == MOUSE_BUTTON_WHEEL_DOWN: dist += 0.2; _update_cam()
func _process(d):
	if holder and not wardrobe: holder.rotate_y(d * 0.6)

func _find_skel(n: Node) -> Skeleton3D:
	if n is Skeleton3D: return n
	for c in n.get_children():
		var r = _find_skel(c)
		if r: return r
	return null
func _grest(sk: Skeleton3D, b: int) -> Transform3D:
	return sk.get_bone_global_rest(b)
func _play(inst: Node, aname: String):
	var skel := _find_skel(inst)
	var src = load("res://anim/UAL1_Standard.glb").instantiate()
	var ap: AnimationPlayer = src.find_child("AnimationPlayer", true, false)
	var ssk := _find_skel(src)
	if skel == null or ap == null or ssk == null:
		print("RETARGET_FAIL"); return
	var a: Animation = ap.get_animation(aname)
	var map := {"root": "Root", "Head": "head"}
	# source bone -> track index
	var rot := {}; var pos := {}
	for i in range(a.get_track_count()):
		var parts = String(a.track_get_path(i)).split(":")
		if parts.size() < 2: continue
		if a.track_get_type(i) == Animation.TYPE_ROTATION_3D: rot[parts[1]] = i
		elif a.track_get_type(i) == Animation.TYPE_POSITION_3D: pos[parts[1]] = i
	var n: int = ssk.get_bone_count()
	var out := Animation.new(); out.length = a.length; out.loop_mode = Animation.LOOP_LINEAR
	var skpath := String(inst.get_path_to(skel))
	var tracks := {}  # target bone -> rot track
	var ptrack := -1
	var steps: int = int(ceil(a.length * 30.0))
	var sg := {}
	var ratio: float = 1.0
	var sp: int = ssk.find_bone("pelvis"); var tp: int = skel.find_bone("pelvis")
	ratio = _grest(skel, tp).origin.y / max(0.0001, _grest(ssk, sp).origin.y)
	for step in range(steps + 1):
		var t: float = min(a.length, step / 30.0)
		var tg := {}  # target bone idx -> global rot (Basis)
		sg.clear()
		for b in range(n):
			var nm := ssk.get_bone_name(b)
			var q: Quaternion = ssk.get_bone_rest(b).basis.get_rotation_quaternion()
			if rot.has(nm): q = a.rotation_track_interpolate(rot[nm], t)
			var par := ssk.get_bone_parent(b)
			var pg: Basis = sg[par] if par >= 0 else Basis()
			sg[b] = pg * Basis(q)
		for b in range(n):
			var nm := ssk.get_bone_name(b)
			var tn: String = map.get(nm, nm)
			var tb := skel.find_bone(tn)
			if tb < 0: continue
			var srest: Basis = _grest(ssk, b).basis
			var trest: Basis = _grest(skel, tb).basis
			tg[tb] = (sg[b] * srest.inverse() * trest).orthonormalized()
		for tb in tg.keys():
			var par := skel.get_bone_parent(tb)
			var pgb: Basis = Basis()
			if par >= 0:
				pgb = tg[par] if tg.has(par) else _grest(skel, par).basis
			var loc: Quaternion = (pgb.inverse() * tg[tb]).get_rotation_quaternion()
			var tname := skel.get_bone_name(tb)
			if not tracks.has(tname):
				var ti := out.add_track(Animation.TYPE_ROTATION_3D)
				out.track_set_path(ti, NodePath("%s:%s" % [skpath, tname]))
				tracks[tname] = ti
			out.rotation_track_insert_key(tracks[tname], t, loc)
		if pos.has("pelvis"):
			if ptrack < 0:
				ptrack = out.add_track(Animation.TYPE_POSITION_3D)
				out.track_set_path(ptrack, NodePath("%s:pelvis" % skpath))
			var v: Vector3 = a.position_track_interpolate(pos["pelvis"], t)
			var sro: Vector3 = ssk.get_bone_rest(sp).origin; var tro: Vector3 = skel.get_bone_rest(tp).origin
			out.position_track_insert_key(ptrack, t, tro + (v - sro) * ratio)
	var lib := AnimationLibrary.new(); lib.add_animation("a", out)
	var np := AnimationPlayer.new(); inst.add_child(np); np.add_animation_library("", lib)
	np.root_node = inst.get_path()
	np.play("a")
	print("RETARGET2 tracks=", out.get_track_count(), " keys/track=", steps + 1)
