class_name AreaBuild

static func box(parent: Node, pos: Vector3, size: Vector3, col: Color, collision := true) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var bm := BoxMesh.new()
	bm.size = size
	mi.mesh = bm
	var m := StandardMaterial3D.new()
	m.albedo_color = col
	mi.material_override = m
	mi.position = pos
	parent.add_child(mi)
	if collision:
		var sb := StaticBody3D.new()
		sb.position = pos
		var cs := CollisionShape3D.new()
		var bs := BoxShape3D.new()
		bs.size = size
		cs.shape = bs
		sb.add_child(cs)
		parent.add_child(sb)
	return mi

static func build(world: Node) -> Dictionary:
	# ground
	var mi := MeshInstance3D.new()
	var pm := PlaneMesh.new()
	pm.size = Vector2(40, 40)
	mi.mesh = pm
	var gm := StandardMaterial3D.new()
	gm.albedo_color = Color(0.45, 0.55, 0.42)
	mi.material_override = gm
	world.add_child(mi)
	var sb := StaticBody3D.new()
	var cs := CollisionShape3D.new()
	var bs := BoxShape3D.new()
	bs.size = Vector3(40, 1, 40)
	cs.shape = bs
	cs.position.y = -0.5
	sb.add_child(cs)
	world.add_child(sb)
	# boundary walls
	box(world, Vector3(0, 1, -20), Vector3(40, 2, 0.5), Color(0.6, 0.58, 0.55))
	box(world, Vector3(0, 1, 20), Vector3(40, 2, 0.5), Color(0.6, 0.58, 0.55))
	box(world, Vector3(-20, 1, 0), Vector3(0.5, 2, 40), Color(0.6, 0.58, 0.55))
	box(world, Vector3(20, 1, 0), Vector3(0.5, 2, 40), Color(0.6, 0.58, 0.55))
	# jump steps up to a platform
	box(world, Vector3(0, 0.175, -6), Vector3(2.2, 0.35, 1.2), Color(0.7, 0.62, 0.5))
	box(world, Vector3(0, 0.35 + 0.175, -7.4), Vector3(2.2, 0.35, 1.2), Color(0.68, 0.6, 0.48))
	box(world, Vector3(0, 0.7 + 0.175, -8.8), Vector3(2.2, 0.35, 1.2), Color(0.66, 0.58, 0.46))
	box(world, Vector3(0, 0.525, -11.2), Vector3(3.4, 1.05, 3.2), Color(0.64, 0.56, 0.44))
	# scattered obstacles
	box(world, Vector3(-3.5, 0.4, -3), Vector3(0.8, 0.8, 0.8), Color(0.72, 0.5, 0.32))
	box(world, Vector3(3.8, 0.4, -4.2), Vector3(0.8, 0.8, 0.8), Color(0.72, 0.5, 0.32))
	box(world, Vector3(-4.5, 0.6, -9), Vector3(0.9, 1.2, 0.9), Color(0.55, 0.5, 0.6))
	box(world, Vector3(4.6, 0.6, -9.5), Vector3(0.9, 1.2, 0.9), Color(0.55, 0.5, 0.6))
	# goal marker on the platform (no collision)
	var goal := MeshInstance3D.new()
	var cyl := CylinderMesh.new()
	cyl.top_radius = 0.35
	cyl.bottom_radius = 0.35
	cyl.height = 0.08
	goal.mesh = cyl
	var gmat := StandardMaterial3D.new()
	gmat.albedo_color = Color(0.95, 0.8, 0.2)
	gmat.emission_enabled = true
	gmat.emission = Color(0.95, 0.8, 0.2)
	goal.material_override = gmat
	goal.position = Vector3(0, 1.09, -11.2)
	world.add_child(goal)
	# spawn point on the ground south of the steps
	return {"spawn": Vector3(0, 0.0, 2.0), "goal": Vector3(0, 1.05, -11.2)}
