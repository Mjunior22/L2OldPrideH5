package l2r.gameserver.scripting.java;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.Reader;
import java.io.StringWriter;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.script.AbstractScriptEngine;
import javax.script.Bindings;
import javax.script.ScriptContext;
import javax.script.ScriptEngineFactory;
import javax.script.ScriptException;
import javax.script.SimpleBindings;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * Compila um script .java em memória e executa o seu main(String[]).
 */
final class JdkScriptEngine extends AbstractScriptEngine
{
	private final ScriptEngineFactory _factory;
	
	JdkScriptEngine(ScriptEngineFactory factory)
	{
		_factory = factory;
	}
	
	@Override
	public Object eval(String script, ScriptContext ctx) throws ScriptException
	{
		final String mainClass = (String) ctx.getAttribute("mainClass");
		if (mainClass == null)
		{
			throw new ScriptException("Atributo mainClass ausente");
		}
		
		final Map<String, byte[]> classes = compile(mainClass, script, (String) ctx.getAttribute("sourcepath"));
		try
		{
			final Class<?> clazz = new MemoryClassLoader(classes).loadClass(mainClass);
			final Method main;
			try
			{
				main = clazz.getMethod("main", String[].class);
			}
			catch (NoSuchMethodException e)
			{
				return clazz;
			}
			
			if (Modifier.isStatic(main.getModifiers()))
			{
				main.setAccessible(true);
				main.invoke(null, (Object) new String[0]);
			}
			return clazz;
		}
		catch (InvocationTargetException e)
		{
			final ScriptException se = new ScriptException("Erro no main de " + mainClass + ": " + e.getCause());
			se.initCause(e.getCause());
			throw se;
		}
		catch (ReflectiveOperationException | LinkageError e)
		{
			final ScriptException se = new ScriptException("Falha ao carregar " + mainClass + ": " + e);
			se.initCause(e);
			throw se;
		}
	}
	
	private static Map<String, byte[]> compile(String mainClass, String source, String sourcePath) throws ScriptException
	{
		final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
		if (compiler == null)
		{
			throw new ScriptException("Compilador não encontrado: rode o servidor com um JDK, não um JRE");
		}
		
		final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
		final Map<String, ByteArrayOutputStream> output = new HashMap<>();
		final File file = new File(sourcePath, mainClass.replace('.', '/') + ".java");
		
		final JavaFileObject unit = new SimpleJavaFileObject(file.toURI(), JavaFileObject.Kind.SOURCE)
		{
			@Override
			public CharSequence getCharContent(boolean ignoreEncodingErrors)
			{
				return source;
			}
		};
		
		try (StandardJavaFileManager standard = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8);
			ForwardingJavaFileManager<StandardJavaFileManager> manager = new ForwardingJavaFileManager<>(standard)
			{
				@Override
				public JavaFileObject getJavaFileForOutput(Location location, String className, JavaFileObject.Kind kind, FileObject sibling)
				{
					return new SimpleJavaFileObject(URI.create("mem:///" + className.replace('.', '/') + kind.extension), kind)
					{
						@Override
						public OutputStream openOutputStream()
						{
							final ByteArrayOutputStream out = new ByteArrayOutputStream();
							output.put(className, out);
							return out;
						}
					};
				}
			})
		{
			final List<String> options = List.of("-g", "-proc:none", "-nowarn", "-encoding", "UTF-8", "-sourcepath", sourcePath, "-classpath", System.getProperty("java.class.path"));
			final StringWriter log = new StringWriter();
			
			if (!compiler.getTask(log, manager, diagnostics, options, null, List.of(unit)).call())
			{
				final StringBuilder sb = new StringBuilder("Falha de compilação\n").append(log);
				for (Diagnostic<?> d : diagnostics.getDiagnostics())
				{
					sb.append(d).append('\n');
				}
				throw new ScriptException(sb.toString());
			}
		}
		catch (IOException e)
		{
			throw new ScriptException(e);
		}
		
		final Map<String, byte[]> classes = new HashMap<>();
		output.forEach((name, bytes) -> classes.put(name, bytes.toByteArray()));
		return classes;
	}
	
	@Override
	public Object eval(Reader reader, ScriptContext ctx) throws ScriptException
	{
		try
		{
			final StringWriter out = new StringWriter();
			reader.transferTo(out);
			return eval(out.toString(), ctx);
		}
		catch (IOException e)
		{
			throw new ScriptException(e);
		}
	}
	
	@Override
	public Bindings createBindings()
	{
		return new SimpleBindings();
	}
	
	@Override
	public ScriptEngineFactory getFactory()
	{
		return _factory;
	}
	
	private static final class MemoryClassLoader extends ClassLoader
	{
		private final Map<String, byte[]> _classes;
		
		MemoryClassLoader(Map<String, byte[]> classes)
		{
			super(ClassLoader.getSystemClassLoader());
			_classes = classes;
		}
		
		@Override
		protected Class<?> findClass(String name) throws ClassNotFoundException
		{
			final byte[] bytes = _classes.get(name);
			if (bytes == null)
			{
				return super.findClass(name);
			}
			return defineClass(name, bytes, 0, bytes.length);
		}
	}
}