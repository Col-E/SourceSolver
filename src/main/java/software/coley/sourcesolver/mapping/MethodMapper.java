package software.coley.sourcesolver.mapping;

import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import jakarta.annotation.Nonnull;
import software.coley.sourcesolver.util.RangeExtractor;
import software.coley.sourcesolver.model.AbstractExpressionModel;
import software.coley.sourcesolver.model.AnnotationExpressionModel;
import software.coley.sourcesolver.model.LiteralExpressionModel;
import software.coley.sourcesolver.model.MethodBodyModel;
import software.coley.sourcesolver.model.MethodModel;
import software.coley.sourcesolver.model.Model;
import software.coley.sourcesolver.model.ModifiersModel;
import software.coley.sourcesolver.model.TypeModel;
import software.coley.sourcesolver.model.TypeParameterModel;
import software.coley.sourcesolver.model.VariableModel;
import software.coley.sourcesolver.util.Range;

import java.util.Collections;
import java.util.List;

public class MethodMapper implements Mapper<MethodModel, MethodTree> {
	@Nonnull
	@Override
	public MethodModel map(@Nonnull MappingContext context, @Nonnull RangeExtractor extractor, @Nonnull MethodTree tree) {
		// Modifiers
		ModifiersMapper.ModifiersParsePair modifiersPair = context.map(ModifiersMapper.class, tree.getModifiers());
		List<AnnotationExpressionModel> annotationModels = modifiersPair.getAnnotations() == null ? Collections.emptyList() : modifiersPair.getAnnotations();
		ModifiersModel modifiers = modifiersPair.isEmpty() ? ModifiersModel.EMPTY : modifiersPair.getModifiers();

		// Type param
		List<TypeParameterModel> typeParameters = tree.getTypeParameters().stream().map(t -> context.map(TypeParameterMapper.class, t)).toList();

		// Return type + parameters
		//  - Constructors are a special case, so we manually make a 'void' return for those
		TypeModel returnType = tree.getReturnType() == null ?
				new TypeModel.Primitive(Range.UNKNOWN, new LiteralExpressionModel(Range.UNKNOWN, LiteralExpressionModel.Kind.VOID, "void")) :
				context.map(TypeMapper.class, tree.getReturnType());
		List<VariableModel> parameters = tree.getParameters().stream().map(p -> context.map(VariableMapper.class, p)).toList();

		// throws X,Y,Z
		List<AbstractExpressionModel> thrownTypes = tree.getThrows().stream().map(t -> context.map(ExpressionMapper.class, t)).toList();

		// default value for annotation methods
		Model defaultValue;
		Tree defaultValueTree = tree.getDefaultValue();
		defaultValue = switch (defaultValueTree) {
			case LiteralTree literalValue -> context.map(LiteralMapper.class, literalValue);
			case MemberSelectTree enumValue -> context.map(MemberSelectMapper.class, enumValue);
			case AnnotationTree annotationValue -> context.map(AnnotationUseMapper.class, annotationValue);
			case null, default -> null;
		};

		// Note: If the type is malformed, then the name is going to be <error>
		//  example: void[] array;
		//   --> The type becomes "array" too which is wrong
		//       Not much we can really do tbh
		//
		// Note: No tree for the name, so just use a string
		//
		// Note: Just like the problem mentioned with names in 'ClassMapper'
		//   some decompilers print the constructors of isolated inner classes with the qualified class name, such as
		//  'Outer.Inner()'. When parsing that, javac does not treat those as constructors, which we need to fix here.
		String name = tree.getName().toString();
		if ("<error>".equals(name)) {
			// If we see that the return type is the "constructor name" in reality then we should reasonably
			// assume this has been misinterpreted as a normal (but busted) method instead of as a constructor.
			String returnTypeName = returnType.getIdentifier().toString();
			String simpleReturnTypeName = returnTypeName.substring(returnTypeName.lastIndexOf('.') + 1);
			if (simpleReturnTypeName.equals(context.getClassName())) {
				name = "<init>";
				returnType = new TypeModel.Primitive(Range.UNKNOWN,
						new LiteralExpressionModel(Range.UNKNOWN, LiteralExpressionModel.Kind.VOID, "void"));
			}
		}

		// Method body { ... }
		BlockTree body = tree.getBody();
		MethodBodyModel methodBody = body == null ? null : context.map(MethodBodyMapper.class, body);

		return new MethodModel(extractor.get(tree), name, modifiers, typeParameters, returnType,
				parameters, defaultValue, thrownTypes, annotationModels, methodBody);
	}
}
