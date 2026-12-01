extends Node3D
# Playground: man + woman in the test area, one stick per character + gesture buttons.
const AreaBuild = preload("res://area_build.gd")
const GESTS := [["Wave", "wave"], ["Cheer", "cheer"], ["Victory", "vic"], ["Silly", "silly"], ["Dance", "dance"],
	["Angry", "angry"], ["Hit", "hit"], ["Dig", "dig"], ["Gather", "gather"], ["Sit", "sit"], ["Jump", "JUMP"]]
var players := {}
var cam: Camera3D
var hud: Control
var sticks := {"M": {"idx": -999, "vec": Vector2.ZERO, "c": Vector2.ZERO, "pos": Vector2.ZERO}, "W": {"idx": -999, "vec": Vector2.ZERO, "c": Vector2.ZERO, "pos": Vector2.ZERO}}
var S := Vector2(540, 960)
var flash := {}
const R := 70.0
const PANEL_H := 440.0

func _ready():
	var win := get_window()
	win.content_scale_mode = Window.CONTENT_SCALE_MODE_CANVAS_ITEMS
	win.content_scale_size = Vector2i(540, 960)
	win.content_scale_aspect = Window.CONTENT_SCALE_ASPECT_EXPAND
	var world := Node3D.new(); add_child(world)
	var info := AreaBuild.build(world)
	var env := WorldEnvironment.new(); var e := Environment.new()
	e.background_mode = Environment.BG_COLOR; e.background_color = Color(0.62, 0.68, 0.75)
	e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR; e.ambient_light_color = Color(0.75, 0.76, 0.8); e.ambient_light_energy = 0.9
	env.environment = e; world.add_child(env)
	var l := DirectionalLight3D.new(); l.rotation_degrees = Vector3(-45, -25, 0); l.light_energy = 1.1; world.add_child(l)
	cam = Camera3D.new(); world.add_child(cam); cam.current = true; cam.keep_aspect = Camera3D.KEEP_WIDTH; cam.fov = 62
	var xs := {"M": -0.9, "W": 0.9}
	for cid in ["M", "W"]:
		var p := CharacterBody3D.new()
		p.set_script(load("res://player.gd"))
		world.add_child(p)
		p.setup(cid)
		p.global_position = Vector3(xs[cid], 0.05, 2.0)
		players[cid] = p
	_share_clips()
	var ui := CanvasLayer.new(); add_child(ui)
	hud = Control.new(); hud.set_anchors_preset(Control.PRESET_FULL_RECT); hud.mouse_filter = Control.MOUSE_FILTER_IGNORE
	ui.add_child(hud)
	hud.draw.connect(_draw_hud)
	get_viewport().size_changed.connect(_layout)
	_layout()
	print("PLAYGROUND_READY")

func _share_clips():
	# both rigs use the same Mixamo skeleton: copy any gesture clip one rig lacks from the other
	for k in ["M", "W"]:
		var other: String = "W" if k == "M" else "M"
		var ap: AnimationPlayer = players[k].ap; var oap: AnimationPlayer = players[other].ap
		for g in GESTS:
			var key: String = g[1]
			if key == "JUMP": continue
			if players[k]._pick(key) != "": continue
			var oc: String = players[other]._pick(key)
			if oc == "": continue
			var a: Animation = oap.get_animation(oc).duplicate()
			ap.get_animation_library("").add_animation(key, a)
			print("CLIP_COPIED ", other, "->", k, " ", oc, " as ", key)

func _layout():
	S = get_viewport().get_visible_rect().size
	var hw := S.x / 2.0
	for k in ["M", "W"]:
		var i := 0 if k == "M" else 1
		sticks[k]["c"] = Vector2(hw * i + hw / 2.0, S.y - 95.0)
		if sticks[k]["idx"] == -999: sticks[k]["pos"] = sticks[k]["c"]
	hud.queue_redraw()

func _btn_rect(i: int, gi: int) -> Rect2:
	var hw := S.x / 2.0
	var col := gi % 3; var row := gi / 3
	var bw := hw / 3.0 - 6.0
	return Rect2(hw * i + 4.0 + col * (bw + 3.0), S.y - PANEL_H + 34.0 + row * 50.0, bw, 46.0)

func _stick_rect(i: int) -> Rect2:
	var hw := S.x / 2.0
	return Rect2(hw * i, S.y - 200.0, hw, 200.0)

func _draw_hud():
	var f := ThemeDB.fallback_font
	hud.draw_rect(Rect2(0, S.y - PANEL_H, S.x, PANEL_H), Color(0.08, 0.09, 0.12, 0.72))
	hud.draw_rect(Rect2(S.x / 2.0 - 1, S.y - PANEL_H, 2, PANEL_H), Color(1, 1, 1, 0.25))
	hud.draw_string(f, Vector2(10, 28), "Waimzel playground (test build) - simulation only", HORIZONTAL_ALIGNMENT_LEFT, -1, 16, Color(1, 1, 1, 0.9))
	hud.draw_rect(Rect2(S.x - 70, 6, 62, 30), Color(0.6, 0.2, 0.2, 0.9))
	hud.draw_string(f, Vector2(S.x - 62, 27), "BACK", HORIZONTAL_ALIGNMENT_LEFT, -1, 16, Color.WHITE)
	for i in range(2):
		var k := "M" if i == 0 else "W"
		var hw := S.x / 2.0
		hud.draw_string(f, Vector2(hw * i + 10, S.y - PANEL_H + 24), "MAN" if i == 0 else "WOMAN", HORIZONTAL_ALIGNMENT_LEFT, -1, 20, Color(0.55, 0.8, 1) if i == 0 else Color(1, 0.65, 0.8))
		for gi in range(GESTS.size()):
			var r := _btn_rect(i, gi)
			var on: bool = flash.get(k + str(gi), 0.0) > 0.0
			hud.draw_rect(r, Color(0.9, 0.7, 0.2, 0.95) if on else Color(0.25, 0.3, 0.4, 0.95))
			hud.draw_string(f, r.position + Vector2(6, 29), GESTS[gi][0], HORIZONTAL_ALIGNMENT_LEFT, r.size.x - 6, 15, Color.WHITE)
		var s: Dictionary = sticks[k]
		hud.draw_circle(s["c"], R, Color(1, 1, 1, 0.12))
		hud.draw_arc(s["c"], R, 0, TAU, 40, Color(1, 1, 1, 0.5), 2.0)
		hud.draw_circle(s["c"] + s["vec"] * R, 30, Color(0.55, 0.8, 1, 0.8) if i == 0 else Color(1, 0.65, 0.8, 0.8))

func _press(idx: int, pos: Vector2):
	if Rect2(S.x - 70, 6, 62, 30).has_point(pos):
		get_tree().quit(); return
	for i in range(2):
		var k := "M" if i == 0 else "W"
		for gi in range(GESTS.size()):
			if _btn_rect(i, gi).has_point(pos):
				_gesture(k, gi); return
		if _stick_rect(i).has_point(pos) and sticks[k]["idx"] == -999:
			sticks[k]["idx"] = idx
			_drag(idx, pos)
			return

func _gesture(k: String, gi: int):
	var p = players[k]
	flash[k + str(gi)] = 0.25
	if GESTS[gi][1] == "JUMP":
		p.want_jump = true
	else:
		p.do_gesture(GESTS[gi][1])
	hud.queue_redraw()

func _drag(idx: int, pos: Vector2):
	for k in sticks.keys():
		var s: Dictionary = sticks[k]
		if s["idx"] == idx:
			var v: Vector2 = (pos - s["c"]) / R
			if v.length() > 1.0: v = v.normalized()
			s["vec"] = v
			hud.queue_redraw()

func _release(idx: int):
	for k in sticks.keys():
		if sticks[k]["idx"] == idx:
			sticks[k]["idx"] = -999; sticks[k]["vec"] = Vector2.ZERO
			hud.queue_redraw()

func _input(e):
	if e is InputEventScreenTouch:
		if e.pressed: _press(e.index, e.position)
		else: _release(e.index)
	elif e is InputEventScreenDrag:
		_drag(e.index, e.position)
	elif e is InputEventMouseButton and e.button_index == MOUSE_BUTTON_LEFT:
		if e.pressed: _press(-1, e.position)
		else: _release(-1)
	elif e is InputEventMouseMotion and (e.button_mask & MOUSE_BUTTON_MASK_LEFT):
		_drag(-1, e.position)

func _physics_process(d):
	var mid := Vector3.ZERO
	for k in ["M", "W"]:
		var p = players[k]
		var v: Vector2 = sticks[k]["vec"]
		if v.length() < 0.15 or p.gesture_left > 0.0:
			p.move_dir = Vector3.ZERO
		else:
			p.move_dir = Vector3(v.x, 0, v.y)
			p.run = v.length() > 0.85
		mid += p.global_position
	mid /= 2.0
	var sep: float = players["M"].global_position.distance_to(players["W"].global_position)
	var back: float = clamp(3.4 + sep * 0.5, 3.4, 8.0)
	var target := mid + Vector3(0, 1.9 + sep * 0.12, back)
	cam.global_position = cam.global_position.lerp(target, min(1.0, d * 4.0)) if cam.global_position != Vector3.ZERO else target
	cam.look_at(Vector3(mid.x, -1.3, mid.z - 0.5), Vector3.UP)
	for key in flash.keys():
		if flash[key] > 0.0:
			flash[key] -= d
			if flash[key] <= 0.0: hud.queue_redraw()
